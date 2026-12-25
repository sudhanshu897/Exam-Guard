package com.examguard.cbt.service;

import com.examguard.cbt.model.ExamQuestion;
import com.examguard.cbt.model.Question;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class PdfParserService {

    /**
     * Extracts text from uploaded PDF file using Apache PDFBox
     */
    public String extractTextFromPdf(MultipartFile file) throws IOException {
        try (InputStream is = file.getInputStream();
             PDDocument document = PDDocument.load(is)) {
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            return stripper.getText(document);
        } catch (InvalidPasswordException e) {
            throw new IllegalArgumentException("The uploaded PDF is password-protected and cannot be read.");
        } catch (IOException e) {
            throw new IllegalArgumentException("Invalid or corrupted PDF file: " + e.getMessage());
        }
    }

    /**
     * Parses raw extracted text into structured Question objects
     */
    public List<Question> parseMcqs(String rawText) {
        if (rawText == null || rawText.trim().isEmpty()) {
            return Collections.emptyList();
        }

        String text = rawText.replaceAll("\r\n", "\n").replaceAll("\r", "\n");
        Map<Integer, Integer> answerKeyMap = extractSeparateAnswerKey(text);

        Pattern qPattern = Pattern.compile("(?m)(?:^|\\n)\\s*(?:Q(?:uestion)?\\.?\\s*(\\d+)[:.]?|(\\d+)[\\.\\)\\-\\]]|\\((\\d+)\\))\\s+");
        Matcher matcher = qPattern.matcher(text);

        List<MatchInfo> matches = new ArrayList<>();
        int fallbackSeq = 1;
        while (matcher.find()) {
            String numStr = matcher.group(1) != null ? matcher.group(1) :
                    (matcher.group(2) != null ? matcher.group(2) : matcher.group(3));
            Integer parsed = safeParseInt(numStr);
            if (parsed == null) {
                continue; // Skip non-question huge numbers like timestamps/IDs
            }
            int qNum = parsed > 0 ? parsed : fallbackSeq;
            fallbackSeq++;
            matches.add(new MatchInfo(matcher.start(), matcher.end(), qNum));
        }

        List<Question> questions = new ArrayList<>();

        if (!matches.isEmpty()) {
            for (int i = 0; i < matches.size(); i++) {
                MatchInfo cur = matches.get(i);
                int start = cur.end;
                int end = (i + 1 < matches.size()) ? matches.get(i + 1).start : text.length();

                String block = text.substring(start, end).trim();
                Question q = parseQuestionBlock(block, cur.qNum, answerKeyMap);
                if (q != null && q.getOptions().size() >= 2) {
                    questions.add(q);
                }
            }
        }

        if (questions.isEmpty()) {
            questions = fallbackParagraphParser(text);
        }

        return questions;
    }

    /**
     * Converts raw parsed Question list into persistent ExamQuestion entities with topic tags
     */
    public List<ExamQuestion> convertToExamQuestions(List<Question> questions) {
        List<ExamQuestion> result = new ArrayList<>();
        for (int i = 0; i < questions.size(); i++) {
            Question q = questions.get(i);
            String topic = inferTopic(q.getQuestion());
            result.add(new ExamQuestion(
                    i + 1,
                    q.getQuestion(),
                    topic,
                    new ArrayList<>(q.getOptions()),
                    q.getCorrectAnswer(),
                    q.getExplanation()
            ));
        }
        return result;
    }

    public String inferTopic(String text) {
        if (text == null) return "General";
        String lower = text.toLowerCase();
        if (lower.contains("data structure") || lower.contains("stack") || lower.contains("queue") || lower.contains("linked list") || lower.contains("tree") || lower.contains("graph")) {
            return "Data Structures";
        }
        if (lower.contains("complexity") || lower.contains("sort") || lower.contains("search") || lower.contains("algorithm") || lower.contains("o(") || lower.contains("binary search")) {
            return "Algorithms";
        }
        if (lower.contains("database") || lower.contains("sql") || lower.contains("acid") || lower.contains("rdbms") || lower.contains("table") || lower.contains("query")) {
            return "Databases & SQL";
        }
        if (lower.contains("operating system") || lower.contains("deadlock") || lower.contains("process") || lower.contains("thread") || lower.contains("cpu") || lower.contains("memory")) {
            return "Operating Systems";
        }
        if (lower.contains("network") || lower.contains("http") || lower.contains("tcp") || lower.contains("ip") || lower.contains("osi") || lower.contains("protocol")) {
            return "Computer Networks";
        }
        if (lower.contains("train") || lower.contains("speed") || lower.contains("ratio") || lower.contains("profit") || lower.contains("percentage") || lower.contains("series") || lower.contains("sister") || lower.contains("photograph")) {
            return "Quantitative & Logic";
        }
        return "General Core";
    }

    private Question parseQuestionBlock(String block, int qNum, Map<Integer, Integer> answerKeyMap) {
        int correctAnswer = -1;
        String explanation = "";

        Pattern ansPattern = Pattern.compile("(?i)(?:Ans(?:wer)?|Correct\\s*(?:Option|Answer)?|Key)\\s*[:=\\-]?\\s*[\\(\\[]?([A-Ea-e1-5])[\\)\\]]?");
        Matcher ansMatcher = ansPattern.matcher(block);
        if (ansMatcher.find()) {
            correctAnswer = charToIndex(ansMatcher.group(1));
        } else if (answerKeyMap.containsKey(qNum)) {
            correctAnswer = answerKeyMap.get(qNum);
        }

        Pattern expPattern = Pattern.compile("(?i)(?:Explanation|Solution|Notes?)\\s*[:\\-]\\s*([\\s\\S]+)$");
        Matcher expMatcher = expPattern.matcher(block);
        if (expMatcher.find()) {
            explanation = expMatcher.group(1).trim();
        }

        String cleanBlock = ansPattern.matcher(block).replaceAll("");
        cleanBlock = expPattern.matcher(cleanBlock).replaceAll("").trim();

        Pattern optPattern = Pattern.compile("(?m)(?:^|\\n|\\s{2,})(?:\\(?([A-Ea-e])\\)|([A-Ea-e])[\\.\\-\\]]|\\[([A-Ea-e])\\])\\s+");
        Matcher optMatcher = optPattern.matcher(cleanBlock);

        List<MatchInfo> optMatches = new ArrayList<>();
        while (optMatcher.find()) {
            String letter = optMatcher.group(1) != null ? optMatcher.group(1) :
                    (optMatcher.group(2) != null ? optMatcher.group(2) : optMatcher.group(3));
            optMatches.add(new MatchInfo(optMatcher.start(), optMatcher.end(), charToIndex(letter)));
        }

        String questionTitle = "";
        List<String> options = new ArrayList<>();

        if (optMatches.size() >= 2) {
            questionTitle = cleanBlock.substring(0, optMatches.get(0).start).replaceAll("\\s+", " ").trim();
            for (int i = 0; i < optMatches.size(); i++) {
                int optStart = optMatches.get(i).end;
                int optEnd = (i + 1 < optMatches.size()) ? optMatches.get(i + 1).start : cleanBlock.length();
                options.add(cleanBlock.substring(optStart, optEnd).replaceAll("\\s+", " ").trim());
            }
        } else {
            String[] lines = cleanBlock.split("\n");
            if (lines.length >= 3) {
                questionTitle = lines[0].trim();
                for (int i = 1; i < lines.length && i <= 5; i++) {
                    String optLine = lines[i].replaceAll("^[A-Ea-e1-5][\\.\\)\\-\\]]\\s*", "").trim();
                    if (!optLine.isEmpty()) {
                        options.add(optLine);
                    }
                }
            }
        }

        if (correctAnswer < 0 || correctAnswer >= options.size()) {
            correctAnswer = -1;
        }

        return new Question(qNum, questionTitle.isEmpty() ? "Question " + qNum : questionTitle, options, correctAnswer, explanation);
    }

    private Map<Integer, Integer> extractSeparateAnswerKey(String text) {
        Map<Integer, Integer> keyMap = new HashMap<>();
        Pattern keySectionPattern = Pattern.compile("(?i)(?:Answer\\s*Key|Answers?|Solutions?|Keys?)\\s*[:\\n]([\\s\\S]+?)(?=$|\\n\\s*\\n\\s*\\n)");
        Matcher sectionMatcher = keySectionPattern.matcher(text);

        String targetText = sectionMatcher.find() ? sectionMatcher.group(1) : text;
        Pattern pairPattern = Pattern.compile("(\\d+)[\\.\\s\\:\\-\\)]+[\\(\\[]?([A-Ea-e])[\\)\\]]?");
        Matcher pairMatcher = pairPattern.matcher(targetText);

        while (pairMatcher.find()) {
            Integer qNum = safeParseInt(pairMatcher.group(1));
            if (qNum != null) {
                int optIdx = charToIndex(pairMatcher.group(2));
                keyMap.put(qNum, optIdx);
            }
        }

        return keyMap;
    }

    private Integer safeParseInt(String val) {
        if (val == null || val.length() > 6) return null;
        try {
            return Integer.parseInt(val);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private List<Question> fallbackParagraphParser(String text) {
        List<Question> questions = new ArrayList<>();
        String[] blocks = text.split("\\n\\s*\\n+");
        int count = 1;

        for (String block : blocks) {
            String[] lines = Arrays.stream(block.split("\n"))
                    .map(String::trim)
                    .filter(l -> !l.isEmpty())
                    .toArray(String[]::new);

            if (lines.length >= 3) {
                String qTitle = lines[0];
                List<String> opts = new ArrayList<>();
                for (int i = 1; i < lines.length && i <= 5; i++) {
                    opts.add(lines[i].replaceAll("^[A-Za-z0-9][\\.\\)\\-]?\\s*", ""));
                }
                if (opts.size() >= 2) {
                    questions.add(new Question(count, qTitle, opts, -1, ""));
                    count++;
                }
            }
        }
        return questions;
    }

    private int charToIndex(String c) {
        if (c == null || c.trim().isEmpty()) return -1;
        char ch = Character.toUpperCase(c.trim().charAt(0));
        switch (ch) {
            case 'A': case '1': return 0;
            case 'B': case '2': return 1;
            case 'C': case '3': return 2;
            case 'D': case '4': return 3;
            case 'E': case '5': return 4;
            default: return -1;
        }
    }

    private static class MatchInfo {
        int start;
        int end;
        int qNum;
        MatchInfo(int start, int end, int qNum) {
            this.start = start;
            this.end = end;
            this.qNum = qNum;
        }
    }
}
