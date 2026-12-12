package com.examguard.cbt.service;

import com.examguard.cbt.dto.*;
import com.examguard.cbt.model.ExamSession;
import com.examguard.cbt.model.Question;
import com.examguard.cbt.model.ViolationEvent;
import org.springframework.stereotype.Service;

import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class ExamService {

    private final Map<String, ExamSession> sessions = new ConcurrentHashMap<>();

    public ExamSession createSession(String title, List<Question> questions) {
        String sessionId = UUID.randomUUID().toString().substring(0, 8);
        ExamSession session = new ExamSession(sessionId);
        session.setTestTitle(title);
        session.setQuestions(questions);
        sessions.put(sessionId, session);
        return session;
    }

    public ExamSession getSession(String sessionId) {
        return sessions.get(sessionId);
    }

    public void updateConfig(String sessionId, ExamConfigDto config) {
        ExamSession session = getSession(sessionId);
        if (session == null) return;

        if (config.getCandidateName() != null && !config.getCandidateName().trim().isEmpty()) {
            session.setCandidateName(config.getCandidateName().trim());
        }
        if (config.getDurationMinutes() > 0) {
            session.setDurationMinutes(config.getDurationMinutes());
        }
        session.setPositiveMarks(config.getPositiveMarks());
        session.setNegativeMarks(config.getNegativeMarks());
        if (config.getProctorMode() != null) {
            session.setProctorMode(config.getProctorMode());
        }
        if (config.getQuestions() != null && !config.getQuestions().isEmpty()) {
            session.setQuestions(config.getQuestions());
        }
    }

    public void startExam(String sessionId) {
        ExamSession session = getSession(sessionId);
        if (session == null) return;
        session.setStartTime(System.currentTimeMillis());
        session.setStatus("IN_PROGRESS");
        session.setTabSwitchCount(0);
        session.getViolations().clear();
    }

    /**
     * Registers a tab switch or window focus loss event in real-time
     * @return Map with updated tabSwitchCount, autoSubmitted flag, and lastViolation
     */
    public Map<String, Object> registerViolation(String sessionId, TabViolationRequest req) {
        ExamSession session = getSession(sessionId);
        Map<String, Object> response = new HashMap<>();

        if (session == null) {
            response.put("error", "Session not found");
            return response;
        }

        session.setTabSwitchCount(session.getTabSwitchCount() + 1);
        String timestamp = new SimpleDateFormat("hh:mm:ss a").format(new Date());

        ViolationEvent event = new ViolationEvent(
                session.getTabSwitchCount(),
                req.getType() != null ? req.getType() : "TAB_SWITCH",
                timestamp,
                req.getDescription() != null ? req.getDescription() : "Tab switch / window focus lost"
        );
        session.getViolations().add(event);

        boolean autoSubmit = false;
        if ("strict".equalsIgnoreCase(session.getProctorMode()) || session.getTabSwitchCount() > 1) {
            session.setStatus("AUTO_SUBMITTED_VIOLATION");
            session.setSubmitReason("Terminated: Tab switch detected during proctoring");
            session.setEndTime(System.currentTimeMillis());
            autoSubmit = true;
        }

        response.put("tabSwitchCount", session.getTabSwitchCount());
        response.put("autoSubmitted", autoSubmit);
        response.put("violation", event);
        return response;
    }

    public ExamResultDto submitExam(String sessionId, ExamSubmitDto submitDto) {
        ExamSession session = getSession(sessionId);
        if (session == null) return null;

        if (session.getEndTime() == 0) {
            session.setEndTime(System.currentTimeMillis());
        }
        if (!"AUTO_SUBMITTED_VIOLATION".equals(session.getStatus())) {
            session.setStatus(submitDto.getReason() != null ? submitDto.getReason() : "COMPLETED");
        }
        session.setSubmitReason(submitDto.getReason());
        if (submitDto.getAnswers() != null) {
            session.setUserAnswers(submitDto.getAnswers());
        }

        return calculateResults(session);
    }

    public ExamResultDto getResults(String sessionId) {
        ExamSession session = getSession(sessionId);
        if (session == null) return null;
        return calculateResults(session);
    }

    private ExamResultDto calculateResults(ExamSession session) {
        ExamResultDto result = new ExamResultDto();
        result.setSessionId(session.getSessionId());
        result.setTestTitle(session.getTestTitle());
        result.setCandidateName(session.getCandidateName());
        result.setStatus(session.getStatus());
        result.setSubmitReason(session.getSubmitReason());
        result.setAutoSubmitted("AUTO_SUBMITTED_VIOLATION".equals(session.getStatus()) ||
                "TAB_SWITCH".equalsIgnoreCase(session.getSubmitReason()));

        List<Question> questions = session.getQuestions();
        Map<Integer, Integer> answers = session.getUserAnswers();

        int correct = 0;
        int incorrect = 0;
        int unattempted = 0;

        List<ExamResultDto.QuestionResultItem> detailed = new ArrayList<>();

        for (int i = 0; i < questions.size(); i++) {
            Question q = questions.get(i);
            Integer userChoice = answers.get(q.getId());
            boolean isAttempted = userChoice != null;
            boolean isCorrect = isAttempted && userChoice == q.getCorrectAnswer();

            double marksEarned = 0.0;
            if (isCorrect) {
                correct++;
                marksEarned = session.getPositiveMarks();
            } else if (isAttempted) {
                incorrect++;
                marksEarned = -Math.abs(session.getNegativeMarks());
            } else {
                unattempted++;
            }

            ExamResultDto.QuestionResultItem item = new ExamResultDto.QuestionResultItem();
            item.setQuestionNumber(i + 1);
            item.setId(q.getId());
            item.setQuestion(q.getQuestion());
            item.setOptions(q.getOptions());
            item.setSelectedOption(userChoice);
            item.setCorrectOption(q.getCorrectAnswer());
            item.setAttempted(isAttempted);
            item.setCorrect(isCorrect);
            item.setMarksEarned(marksEarned);
            item.setExplanation(q.getExplanation());
            detailed.add(item);
        }

        double maxMarks = questions.size() * session.getPositiveMarks();
        double rawScore = (correct * session.getPositiveMarks()) - (incorrect * Math.abs(session.getNegativeMarks()));
        double totalScore = Math.max(0.0, Math.round(rawScore * 100.0) / 100.0);
        double percentage = maxMarks > 0 ? Math.round((totalScore / maxMarks) * 1000.0) / 10.0 : 0.0;
        double accuracy = (correct + incorrect) > 0 ? Math.round(((double) correct / (correct + incorrect)) * 1000.0) / 10.0 : 0.0;

        long durationSeconds = (session.getEndTime() > session.getStartTime() && session.getStartTime() > 0)
                ? (session.getEndTime() - session.getStartTime()) / 1000
                : 0;

        result.setTotalQuestions(questions.size());
        result.setAttemptedCount(correct + incorrect);
        result.setUnattemptedCount(unattempted);
        result.setCorrectCount(correct);
        result.setIncorrectCount(incorrect);
        result.setMaxMarks(maxMarks);
        result.setTotalScore(totalScore);
        result.setPercentage(percentage);
        result.setAccuracy(accuracy);
        result.setTabSwitchCount(session.getTabSwitchCount());
        result.setViolations(session.getViolations());
        result.setIntegrityStatus(session.getTabSwitchCount() == 0 ? "CLEAN" :
                (session.getTabSwitchCount() == 1 ? "FLAGGED" : "DISQUALIFIED"));
        result.setTimeSpentSeconds(durationSeconds);
        result.setTimeSpentFormatted(formatSeconds(durationSeconds));
        result.setSubmissionTime(new SimpleDateFormat("yyyy-MM-dd hh:mm a").format(new Date()));
        result.setDetailedResults(detailed);

        return result;
    }

    private String formatSeconds(long sec) {
        long m = sec / 60;
        long s = sec % 60;
        return String.format("%02d:%02d", m, s);
    }

    public List<Question> getSampleQuestions(String type) {
        List<Question> list = new ArrayList<>();
        if ("aptitude".equalsIgnoreCase(type)) {
            list.add(new Question(1, "If a train traveling at 72 km/h crosses a 200m platform in 20 seconds, what is train length?",
                    List.of("150 meters", "200 meters", "250 meters", "300 meters"), 1, "Speed = 20 m/s. In 20s, distance = 400m. 400 - 200 = 200m."));
            list.add(new Question(2, "Complete the series: 2, 6, 12, 20, 30, ?",
                    List.of("40", "42", "44", "48"), 1, "Differences: +4, +6, +8, +10, +12 -> 30 + 12 = 42."));
            list.add(new Question(3, "Which number is both a perfect square and a perfect cube?",
                    List.of("16", "36", "64", "100"), 2, "64 is 8 squared and 4 cubed."));
        } else {
            // Default CS
            list.add(new Question(1, "Which data structure follows the Last In First Out (LIFO) order?",
                    List.of("Queue", "Stack", "Binary Tree", "Linked List"), 1, "Stack follows LIFO."));
            list.add(new Question(2, "What is the average time complexity of searching in a balanced Binary Search Tree (BST)?",
                    List.of("O(1)", "O(N)", "O(log N)", "O(N log N)"), 2, "Balanced BST height is log N, giving O(log N) lookup."));
            list.add(new Question(3, "In relational databases, which property ensures transactions are fully completed or rolled back?",
                    List.of("Atomicity", "Consistency", "Isolation", "Durability"), 0, "Atomicity ('All or nothing') ensures this."));
            list.add(new Question(4, "Which protocol is primarily used for secure, encrypted web communication?",
                    List.of("HTTP", "FTP", "HTTPS", "SMTP"), 2, "HTTPS uses TLS/SSL to encrypt HTTP traffic."));
        }
        return list;
    }
}
