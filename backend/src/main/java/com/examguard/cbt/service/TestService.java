package com.examguard.cbt.service;

import com.examguard.cbt.dto.test.*;
import com.examguard.cbt.model.*;
import com.examguard.cbt.repository.ExamAttemptRepository;
import com.examguard.cbt.repository.ExamTestRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Single unified service replacing AdminService + StudentService.
 * Every mutating operation accepts (userId, guestId) and enforces ownership.
 */
@Service
public class TestService {

    private final ExamTestRepository testRepository;
    private final ExamAttemptRepository attemptRepository;
    private final PdfParserService pdfParserService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public TestService(ExamTestRepository testRepository,
                       ExamAttemptRepository attemptRepository,
                       PdfParserService pdfParserService) {
        this.testRepository = testRepository;
        this.attemptRepository = attemptRepository;
        this.pdfParserService = pdfParserService;
    }

    // =========================================================
    // TEST CRUD
    // =========================================================

    @Transactional
    public TestSummaryDto createTestFromPdf(MultipartFile file, String title, String category,
                                            int durationMinutes, double posMarks, double negMarks,
                                            String proctorMode, User owner, String guestId) throws IOException {
        return createTestFromPdf(file, title, category, durationMinutes, posMarks, negMarks,
                proctorMode, owner, guestId, null, null, null);
    }

    @Transactional
    public TestSummaryDto createTestFromPdf(MultipartFile file, String title, String category,
                                            int durationMinutes, double posMarks, double negMarks,
                                            String proctorMode, User owner, String guestId,
                                            String uploaderName, String uploaderEmail, Boolean shuffleQuestions) throws IOException {
        String extractedText = pdfParserService.extractTextFromPdf(file);
        List<Question> rawQuestions = pdfParserService.parseMcqs(extractedText);

        if (rawQuestions.isEmpty()) {
            throw new IllegalArgumentException("No MCQ questions could be parsed from the PDF.");
        }

        List<ExamQuestion> questions = pdfParserService.convertToExamQuestions(rawQuestions);

        String origName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "document.pdf";
        String testTitle = (title != null && !title.trim().isEmpty())
                ? title.trim()
                : origName.replaceFirst("[.][^.]+$", "");

        ExamTest test = new ExamTest(
                testTitle,
                "Extracted from PDF: " + origName,
                category != null && !category.trim().isEmpty() ? category.trim() : "General",
                durationMinutes > 0 ? durationMinutes : 15,
                posMarks > 0 ? posMarks : 1.0,
                negMarks >= 0 ? negMarks : 0.0,
                proctorMode != null ? proctorMode : "strict",
                owner,
                owner == null ? guestId : null
        );
        test.setPdfFilename(origName);
        test.setUploaderName(cleanOptional(uploaderName, owner != null ? owner.getFullName() : null));
        test.setUploaderEmail(cleanOptional(uploaderEmail, owner != null ? owner.getEmail() : null));
        test.setShuffleQuestions(shuffleQuestions != null ? shuffleQuestions : Boolean.FALSE);
        test.setOcrUsed(Boolean.FALSE);
        test.setAiUsed(Boolean.FALSE);
        test.setShareLinkCode(UUID.randomUUID().toString().replace("-", "").substring(0, 12));
        test.setShareLinkEnabled(Boolean.TRUE);
        test.setQuestions(questions);
        return mapToTestSummary(testRepository.save(test));
    }

    private String cleanOptional(String val, String fallback) {
        if (val != null && !val.trim().isEmpty()) return val.trim();
        return fallback;
    }

    @Transactional
    public TestSummaryDto createTestManually(CreateTestRequest req, User owner, String guestId) {
        if (req.getTitle() == null || req.getTitle().trim().isEmpty()) {
            throw new IllegalArgumentException("Test title is required.");
        }
        if (req.getQuestions() == null || req.getQuestions().isEmpty()) {
            throw new IllegalArgumentException("At least one question is required.");
        }

        ExamTest test = new ExamTest(
                req.getTitle().trim(),
                req.getDescription() != null ? req.getDescription().trim() : "",
                req.getCategory() != null ? req.getCategory().trim() : "General",
                req.getDurationMinutes() > 0 ? req.getDurationMinutes() : 10,
                req.getPositiveMarks() > 0 ? req.getPositiveMarks() : 1.0,
                req.getNegativeMarks() >= 0 ? req.getNegativeMarks() : 0.0,
                req.getProctorMode() != null ? req.getProctorMode() : "strict",
                owner,
                owner == null ? guestId : null
        );

        List<ExamQuestion> questions = new ArrayList<>();
        for (int i = 0; i < req.getQuestions().size(); i++) {
            CreateTestRequest.QuestionItem item = req.getQuestions().get(i);
            questions.add(new ExamQuestion(i + 1, item.getQuestion(),
                    item.getTopic() != null ? item.getTopic() : "General",
                    item.getOptions(), item.getCorrectAnswer(), item.getExplanation()));
        }
        test.setQuestions(questions);
        return mapToTestSummary(testRepository.save(test));
    }

    /** All active tests (public list). */
    public List<TestSummaryDto> getActiveTests() {
        return testRepository.findByActiveTrueOrderByCreatedAtDesc().stream()
                .map(this::mapToTestSummary).collect(Collectors.toList());
    }

    /** All tests visible to the given caller (their own tests). */
    public List<TestSummaryDto> getMyTests(User owner, String guestId) {
        List<ExamTest> tests;
        if (owner != null) {
            tests = testRepository.findByCreatedByOrderByCreatedAtDesc(owner);
        } else if (guestId != null) {
            tests = testRepository.findByCreatedByGuestIdOrderByCreatedAtDesc(guestId);
        } else {
            tests = Collections.emptyList();
        }
        return tests.stream().map(this::mapToTestSummary).collect(Collectors.toList());
    }

    /** Admin-style: all tests in the system. */
    public List<TestSummaryDto> getAllTests() {
        return testRepository.findAll().stream()
                .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                .map(this::mapToTestSummary).collect(Collectors.toList());
    }

    public ExamTest getTestByIdOrThrow(Long testId) {
        return testRepository.findById(testId)
                .orElseThrow(() -> new NoSuchElementException("Test not found: " + testId));
    }

    @Transactional
    public TestSummaryDto toggleTestStatus(Long testId, User caller, String guestId) {
        ExamTest test = getTestByIdOrThrow(testId);
        assertOwns(test, caller, guestId);
        test.setActive(!test.isActive());
        return mapToTestSummary(testRepository.save(test));
    }

    @Transactional
    public void deleteTest(Long testId, User caller, String guestId) {
        ExamTest test = getTestByIdOrThrow(testId);
        assertOwns(test, caller, guestId);
        testRepository.delete(test);
    }

    // =========================================================
    // ATTEMPTS
    // =========================================================

    @Transactional
    public StudentTestViewDto startAttempt(Long testId, User student, String guestId) {
        return startAttempt(testId, student, guestId, null, null);
    }

    @Transactional
    public StudentTestViewDto startAttempt(Long testId, User student, String guestId,
                                           String candidateName, String candidateEmail) {
        ExamTest test = getTestByIdOrThrow(testId);
        if (!test.isActive()) throw new IllegalStateException("This exam is currently not active.");
        if (test.getQuestions() == null || test.getQuestions().isEmpty()) {
            throw new IllegalStateException("This exam has no questions.");
        }
        boolean hasUnansweredKey = test.getQuestions().stream()
                .anyMatch(q -> q.getCorrectAnswer() < 0
                        || q.getOptions() == null
                        || q.getCorrectAnswer() >= q.getOptions().size());
        if (hasUnansweredKey) {
            throw new IllegalStateException("All questions must have a correct answer set in the editor before starting this test.");
        }

        ExamAttempt attempt = new ExamAttempt();
        attempt.setAttemptCode(UUID.randomUUID().toString());
        attempt.setTest(test);
        if (student != null) {
            attempt.setStudent(student);
        } else {
            attempt.setGuestId(guestId);
        }
        attempt.setCandidateName(cleanOptional(candidateName, student != null ? student.getFullName() : null));
        attempt.setCandidateEmail(cleanOptional(candidateEmail, student != null ? student.getEmail() : null));
        attempt.setTotalQuestions(test.getQuestions().size());
        attempt.setMaxMarks(test.getQuestions().size() * test.getPositiveMarks());
        attempt.setStatus("IN_PROGRESS");
        attempt.setStartedAt(LocalDateTime.now());
        attempt.setResumeCount(0);
        attemptRepository.save(attempt);

        StudentTestViewDto view = new StudentTestViewDto();
        view.setAttemptCode(attempt.getAttemptCode());
        view.setTestId(test.getId());
        view.setTitle(test.getTitle());
        view.setCategory(test.getCategory());
        view.setDurationMinutes(test.getDurationMinutes());
        view.setPositiveMarks(test.getPositiveMarks());
        view.setNegativeMarks(test.getNegativeMarks());
        view.setProctorMode(test.getProctorMode());
        view.setRemainingSeconds(test.getDurationMinutes() * 60L);
        view.setQuestions(test.getQuestions().stream()
                .map(q -> new StudentTestViewDto.StudentQuestionItem(
                        q.getId(), q.getQuestionNumber(), q.getQuestion(), q.getTopic(), q.getOptions()))
                .collect(Collectors.toList()));
        return view;
    }

    @Transactional
    public Map<String, Object> recordTabViolation(String attemptCode, String type, String description,
                                                   User caller, String guestId) {
        return recordTabViolation(attemptCode, type, description, null, caller, guestId);
    }

    @Transactional
    public Map<String, Object> recordTabViolation(String attemptCode, String type, String description,
                                                   Long awayDurationMillis, User caller, String guestId) {
        ExamAttempt attempt = getAttemptOrThrow(attemptCode);
        assertAttemptOwns(attempt, caller, guestId);

        Map<String, Object> response = new HashMap<>();
        if (!"IN_PROGRESS".equals(attempt.getStatus())) {
            response.put("error", "Exam is not in progress.");
            response.put("autoSubmitted", attempt.isAutoSubmitted());
            response.put("tabSwitchCount", attempt.getTabSwitchCount());
            response.put("totalAwayMillis", attempt.getTotalAwayMillis());
            return response;
        }

        long awayMs = (awayDurationMillis != null && awayDurationMillis > 0) ? awayDurationMillis : 0L;
        if (awayMs > 0) {
            attempt.setTotalAwayMillis(attempt.getTotalAwayMillis() + awayMs);
        }

        attempt.setTabSwitchCount(attempt.getTabSwitchCount() + 1);
        String timestamp = new SimpleDateFormat("hh:mm:ss a").format(new Date());
        ViolationRecord record = new ViolationRecord(
                attempt.getTabSwitchCount(),
                type != null ? type : "TAB_SWITCH",
                timestamp,
                description != null ? description : "Candidate changed tab or lost focus"
        );
        record.setAwayDurationMillis(awayMs);
        record.setRecordedAt(LocalDateTime.now());
        attempt.getViolations().add(record);
        attempt.setIntegrityStatus("FLAGGED");

        attemptRepository.save(attempt);
        response.put("tabSwitchCount", attempt.getTabSwitchCount());
        response.put("totalAwayMillis", attempt.getTotalAwayMillis());
        response.put("autoSubmitted", false);
        response.put("warning", true);
        response.put("violation", record);
        return response;
    }

    /** Persists cumulative away duration (Page Visibility API) live during the exam without adding a duplicate switch. */
    @Transactional
    public Map<String, Object> recordAwayTime(String attemptCode, long awayDurationMillis,
                                              User caller, String guestId) {
        ExamAttempt attempt = getAttemptOrThrow(attemptCode);
        assertAttemptOwns(attempt, caller, guestId);

        if (awayDurationMillis > 0 && awayDurationMillis < 24 * 60 * 60 * 1000L) {
            attempt.setTotalAwayMillis(attempt.getTotalAwayMillis() + awayDurationMillis);
            List<ViolationRecord> violations = attempt.getViolations();
            if (!violations.isEmpty()) {
                ViolationRecord latest = violations.get(violations.size() - 1);
                latest.setAwayDurationMillis(latest.getAwayDurationMillis() + awayDurationMillis);
            }
            attemptRepository.save(attempt);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalAwayMillis", attempt.getTotalAwayMillis());
        out.put("tabSwitchCount", attempt.getTabSwitchCount());
        return out;
    }

    @Transactional
    public FullResultResponse submitAttempt(String attemptCode, StudentSubmitRequest req,
                                             User caller, String guestId) {
        ExamAttempt attempt = getAttemptOrThrow(attemptCode);
        assertAttemptOwns(attempt, caller, guestId);

        if (!"IN_PROGRESS".equals(attempt.getStatus())) {
            throw new IllegalStateException("This attempt has already been submitted.");
        }

        ExamTest test = attempt.getTest();
        LocalDateTime now = LocalDateTime.now();
        attempt.setSubmittedAt(now);

        long maxAllowedSeconds = Math.max(60L, test.getDurationMinutes() * 60L);
        long graceSeconds = 15L;
        boolean timedOut = false;
        // Server-calculated time taken (do not trust client-supplied duration)
        if (attempt.getStartedAt() != null) {
            long serverSeconds = Math.max(0L, java.time.Duration.between(attempt.getStartedAt(), now).getSeconds());
            if (serverSeconds > maxAllowedSeconds + graceSeconds) {
                timedOut = true;
                attempt.setTimeSpentSeconds(maxAllowedSeconds);
            } else {
                attempt.setTimeSpentSeconds(Math.min(serverSeconds, maxAllowedSeconds));
            }
        } else {
            attempt.setTimeSpentSeconds(0L);
        }

        String requestedReason = req != null && req.getReason() != null ? req.getReason() : "MANUAL";
        if (timedOut) {
            attempt.setStatus("COMPLETED");
            attempt.setSubmitReason("TIMEOUT");
            attempt.setAutoSubmitted(true);
        } else {
            attempt.setStatus("COMPLETED");
            attempt.setSubmitReason(requestedReason);
            attempt.setAutoSubmitted("TIMEOUT".equalsIgnoreCase(requestedReason)
                    || "time_expired".equalsIgnoreCase(requestedReason));
        }

        Map<Long, Integer> answers = (req != null && req.getAnswers() != null) ? req.getAnswers() : new HashMap<>();
        try { attempt.setAnswersJson(objectMapper.writeValueAsString(answers)); }
        catch (Exception e) { attempt.setAnswersJson("{}"); }

        // Score calculation
        int correct = 0, incorrect = 0, unattempted = 0;
        double rawScore = 0.0;
        Map<String, TopicStatsHolder> topicStats = new LinkedHashMap<>();

        for (ExamQuestion q : test.getQuestions()) {
            String topic = q.getTopic() != null ? q.getTopic() : "General";
            topicStats.putIfAbsent(topic, new TopicStatsHolder(topic));
            TopicStatsHolder h = topicStats.get(topic);
            h.totalQuestions++;

            Integer choice = answers.get(q.getId());
            boolean attempted = choice != null;
            boolean isCorrect = attempted && (choice == q.getCorrectAnswer());

            if (isCorrect)       { correct++;    rawScore += test.getPositiveMarks();  h.correct++;  h.score += test.getPositiveMarks(); }
            else if (attempted)  { incorrect++;  rawScore -= Math.abs(test.getNegativeMarks()); h.incorrect++; h.score -= Math.abs(test.getNegativeMarks()); }
            else                 { unattempted++; h.unattempted++; }
            h.maxScore += test.getPositiveMarks();
        }

        double maxMarks = test.getQuestions().size() * test.getPositiveMarks();
        double finalScore = Math.max(0.0, Math.round(rawScore * 100.0) / 100.0);
        double percentage = maxMarks > 0 ? Math.round((finalScore / maxMarks) * 1000.0) / 10.0 : 0.0;
        double accuracy = (correct + incorrect) > 0
                ? Math.round(((double) correct / (correct + incorrect)) * 1000.0) / 10.0 : 0.0;

        attempt.setCorrectCount(correct);
        attempt.setIncorrectCount(incorrect);
        attempt.setUnattemptedCount(unattempted);
        attempt.setAttemptedCount(correct + incorrect);
        attempt.setMaxMarks(maxMarks);
        attempt.setTotalScore(finalScore);
        attempt.setPercentage(percentage);
        attempt.setAccuracy(accuracy);

        if (attempt.getTabSwitchCount() == 0) attempt.setIntegrityStatus("CLEAN");
        else if (!"DISQUALIFIED".equals(attempt.getIntegrityStatus())) attempt.setIntegrityStatus("FLAGGED");

        List<TopicAnalysisDto> topicList = topicStats.values().stream().map(h -> {
            double acc = (h.correct + h.incorrect) > 0
                    ? Math.round(((double) h.correct / (h.correct + h.incorrect)) * 1000.0) / 10.0 : 0.0;
            return new TopicAnalysisDto(h.topic, h.totalQuestions, h.correct, h.incorrect, h.unattempted,
                    Math.max(0.0, Math.round(h.score * 100.0) / 100.0), h.maxScore, acc);
        }).collect(Collectors.toList());

        try { attempt.setTopicBreakdownJson(objectMapper.writeValueAsString(topicList)); }
        catch (Exception e) { attempt.setTopicBreakdownJson("[]"); }

        attemptRepository.save(attempt);
        return buildFullResult(attempt, answers, topicList);
    }

    public FullResultResponse getFullResult(String attemptCode, User caller, String guestId) {
        ExamAttempt attempt = getAttemptOrThrow(attemptCode);
        assertAttemptOwns(attempt, caller, guestId);

        Map<Long, Integer> answers = new HashMap<>();
        try { if (attempt.getAnswersJson() != null) answers = objectMapper.readValue(attempt.getAnswersJson(), new TypeReference<>() {}); }
        catch (Exception ignored) {}

        List<TopicAnalysisDto> topicList = new ArrayList<>();
        try { if (attempt.getTopicBreakdownJson() != null) topicList = objectMapper.readValue(attempt.getTopicBreakdownJson(), new TypeReference<>() {}); }
        catch (Exception ignored) {}

        return buildFullResult(attempt, answers, topicList);
    }

    public List<AttemptSummaryDto> getMyAttempts(User student, String guestId) {
        List<ExamAttempt> attempts;
        if (student != null) {
            attempts = attemptRepository.findByStudentOrderBySubmittedAtDesc(student);
        } else if (guestId != null) {
            attempts = attemptRepository.findByGuestIdOrderBySubmittedAtDesc(guestId);
        } else {
            attempts = Collections.emptyList();
        }
        return attempts.stream().map(this::mapToAttemptSummary).collect(Collectors.toList());
    }

    /** All attempts — called only from export paths (open but no ownership check needed there). */
    public List<AttemptSummaryDto> getAllAttempts(Long testId) {
        List<ExamAttempt> attempts = testId != null
                ? attemptRepository.findByTestOrderBySubmittedAtDesc(getTestByIdOrThrow(testId))
                : attemptRepository.findAllByOrderBySubmittedAtDesc();
        return attempts.stream().map(this::mapToAttemptSummary).collect(Collectors.toList());
    }

    public Map<String, Object> getDashboardStats() {
        List<ExamTest> tests = testRepository.findAll();
        List<ExamAttempt> attempts = attemptRepository.findAll();
        int totalQuestions = tests.stream().mapToInt(t -> t.getQuestions().size()).sum();
        long totalViolations = attempts.stream().mapToLong(ExamAttempt::getTabSwitchCount).sum();
        long clean = attempts.stream().filter(a -> a.getTabSwitchCount() == 0).count();

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalTests", tests.size());
        stats.put("totalQuestions", totalQuestions);
        stats.put("totalAttempts", attempts.size());
        stats.put("totalViolations", totalViolations);
        stats.put("cleanAttempts", clean);
        stats.put("cleanIntegrityRate", attempts.isEmpty() ? 100.0
                : Math.round(((double) clean / attempts.size()) * 1000.0) / 10.0);
        return stats;
    }

    // =========================================================
    // MAPPING HELPERS
    // =========================================================

    public AttemptSummaryDto mapToAttemptSummary(ExamAttempt a) {
        AttemptSummaryDto dto = new AttemptSummaryDto();
        dto.setId(a.getId());
        dto.setAttemptCode(a.getAttemptCode());
        dto.setTestId(a.getTest().getId());
        dto.setTestTitle(a.getTest().getTitle());
        dto.setCategory(a.getTest().getCategory());
        dto.setStudentName(a.getOwnerName());
        dto.setStudentUsername(a.getOwnerUsername());
        dto.setStudentEmail(a.getOwnerEmail());
        dto.setTotalAwaySeconds(Math.round(a.getTotalAwayMillis() / 1000.0));
        dto.setResumeCount(a.getResumeCount());
        dto.setTotalScore(a.getTotalScore());
        dto.setMaxMarks(a.getMaxMarks());
        dto.setPercentage(a.getPercentage());
        dto.setAccuracy(a.getAccuracy());
        dto.setTimeSpentSeconds(a.getTimeSpentSeconds());
        long m = a.getTimeSpentSeconds() / 60, s = a.getTimeSpentSeconds() % 60;
        dto.setTimeSpentFormatted(String.format("%02d:%02d", m, s));
        dto.setTabSwitchCount(a.getTabSwitchCount());
        dto.setIntegrityStatus(a.getIntegrityStatus());
        dto.setStatus(a.getStatus());
        dto.setAutoSubmitted(a.isAutoSubmitted());
        dto.setSubmitReason(a.getSubmitReason());
        dto.setStartedAt(a.getStartedAt());
        dto.setSubmittedAt(a.getSubmittedAt());
        return dto;
    }

    public TestSummaryDto mapToTestSummary(ExamTest t) {
        TestSummaryDto dto = new TestSummaryDto();
        dto.setId(t.getId());
        dto.setTitle(t.getTitle());
        dto.setDescription(t.getDescription());
        dto.setCategory(t.getCategory());
        dto.setDurationMinutes(t.getDurationMinutes());
        dto.setPositiveMarks(t.getPositiveMarks());
        dto.setNegativeMarks(t.getNegativeMarks());
        dto.setProctorMode(t.getProctorMode());
        dto.setQuestionCount(t.getQuestions() != null ? t.getQuestions().size() : 0);
        int unansweredKeys = t.getQuestions() == null ? 0 : (int) t.getQuestions().stream()
                .filter(q -> q.getCorrectAnswer() < 0 || q.getOptions() == null || q.getCorrectAnswer() >= q.getOptions().size())
                .count();
        dto.setUnansweredKeyCount(unansweredKeys);
        dto.setAttemptCount(attemptRepository.countByTest(t));
        dto.setCreatedByName(t.getUploaderName() != null ? t.getUploaderName()
                : (t.getCreatedBy() != null ? t.getCreatedBy().getFullName() : "Guest"));
        dto.setPdfFilename(t.getPdfFilename());
        dto.setUploaderName(t.getUploaderName());
        dto.setUploaderEmail(t.getUploaderEmail());
        dto.setShuffleQuestions(t.getShuffleQuestions());
        dto.setOcrUsed(t.getOcrUsed());
        dto.setAiUsed(t.getAiUsed());
        dto.setShareLinkEnabled(t.getShareLinkEnabled());
        dto.setCreatedAt(t.getCreatedAt());
        dto.setActive(t.isActive());
        return dto;
    }

    private FullResultResponse buildFullResult(ExamAttempt attempt, Map<Long, Integer> answers,
                                                List<TopicAnalysisDto> topicList) {
        FullResultResponse resp = new FullResultResponse();
        resp.setAttempt(mapToAttemptSummary(attempt));
        resp.setTopicAnalysis(topicList);
        resp.setViolations(attempt.getViolations());

        ExamTest test = attempt.getTest();
        List<FullResultResponse.QuestionReviewItem> reviews = new ArrayList<>();
        for (ExamQuestion q : test.getQuestions()) {
            FullResultResponse.QuestionReviewItem item = new FullResultResponse.QuestionReviewItem();
            item.setQuestionNumber(q.getQuestionNumber());
            item.setQuestionId(q.getId());
            item.setQuestion(q.getQuestion());
            item.setTopic(q.getTopic());
            item.setOptions(q.getOptions());
            Integer selected = answers.get(q.getId());
            item.setSelectedOption(selected);
            item.setCorrectOption(q.getCorrectAnswer());
            item.setAttempted(selected != null);
            boolean correct = selected != null && selected == q.getCorrectAnswer();
            item.setCorrect(correct);
            item.setMarksEarned(correct ? attempt.getTest().getPositiveMarks()
                    : (selected != null ? -Math.abs(attempt.getTest().getNegativeMarks()) : 0.0));
            item.setExplanation(q.getExplanation());
            reviews.add(item);
        }
        resp.setQuestionReviews(reviews);
        return resp;
    }

    // =========================================================
    // QUESTION EDITOR (owner-only)
    // =========================================================

    /** Returns questions WITH correctAnswer for the owner to review and edit. */
    public List<QuestionEditorItem> getQuestionsForEditor(Long testId, User caller, String guestId) {
        ExamTest test = getTestByIdOrThrow(testId);
        assertOwns(test, caller, guestId);
        return test.getQuestions().stream().map(q -> {
            QuestionEditorItem item = new QuestionEditorItem();
            item.setId(q.getId());
            item.setQuestionNumber(q.getQuestionNumber());
            item.setQuestion(q.getQuestion());
            item.setTopic(q.getTopic());
            item.setOptions(q.getOptions());
            item.setCorrectAnswer(q.getCorrectAnswer());
            item.setExplanation(q.getExplanation());
            return item;
        }).collect(Collectors.toList());
    }

    /**
     * Bulk-replace all questions of a test (owner only).
     * correctAnswer == -1 means "not yet set".
     */
    @Transactional
    public TestSummaryDto saveQuestionsFromEditor(Long testId,
                                                   List<QuestionEditorItem> items,
                                                   User caller, String guestId) {
        ExamTest test = getTestByIdOrThrow(testId);
        assertOwns(test, caller, guestId);

        List<ExamQuestion> updated = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            QuestionEditorItem item = items.get(i);
            ExamQuestion q = new ExamQuestion();
            q.setQuestionNumber(i + 1);
            q.setQuestion(item.getQuestion() != null ? item.getQuestion().trim() : "Question " + (i+1));
            q.setTopic(item.getTopic() != null && !item.getTopic().isBlank() ? item.getTopic().trim() : "General");
            q.setOptions(item.getOptions() != null ? item.getOptions() : new ArrayList<>());
            q.setCorrectAnswer(item.getCorrectAnswer());
            q.setExplanation(item.getExplanation() != null ? item.getExplanation() : "");
            updated.add(q);
        }
        test.getQuestions().clear();
        test.getQuestions().addAll(updated);
        return mapToTestSummary(testRepository.save(test));
    }

    /**
     * Apply an answer key supplied as a 1-indexed map  { questionNumber → 0-based option index }.
     * Questions not present in the map keep their existing answer (or -1).
     * Returns the updated TestSummaryDto (with the new unansweredKeyCount).
     */
    @Transactional
    public TestSummaryDto applyAnswerKey(Long testId,
                                          Map<Integer, Integer> key,
                                          User caller, String guestId) {
        ExamTest test = getTestByIdOrThrow(testId);
        assertOwns(test, caller, guestId);

        for (ExamQuestion q : test.getQuestions()) {
            Integer answer = key.get(q.getQuestionNumber());
            if (answer != null && answer >= 0 && q.getOptions() != null && answer < q.getOptions().size()) {
                q.setCorrectAnswer(answer);
            }
        }
        return mapToTestSummary(testRepository.save(test));
    }

    /**
     * Parse "1-B, 2-D, 3-A ..." text and return a 1-indexed answer map.
     * Accepts separators: comma, newline, semicolon.
     * Accepts letter (A/B/C/D) or 1-based digit (1/2/3/4).
     */
    public static Map<Integer, Integer> parseAnswerKeyText(String text) {
        Map<Integer, Integer> map = new LinkedHashMap<>();
        if (text == null || text.isBlank()) return map;
        // split on comma, newline, semicolon
        String[] tokens = text.split("[,\n;]+");
        for (String token : tokens) {
            token = token.trim();
            if (token.isBlank()) continue;
            // pattern: <number> (separator) <A-D or 1-4>
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("(\\d+)\\s*[-:\\s\\.)]\\s*([A-Ea-e1-5])")
                    .matcher(token);
            if (m.find()) {
                int qNum = Integer.parseInt(m.group(1));
                String ans = m.group(2).toUpperCase();
                int idx;
                switch (ans) {
                    case "A": case "1": idx = 0; break;
                    case "B": case "2": idx = 1; break;
                    case "C": case "3": idx = 2; break;
                    case "D": case "4": idx = 3; break;
                    case "E": case "5": idx = 4; break;
                    default: idx = 0;
                }
                map.put(qNum, idx);
            }
        }
        return map;
    }

    // =========================================================
    // OWNERSHIP ASSERTIONS
    // =========================================================

    private ExamAttempt getAttemptOrThrow(String attemptCode) {
        return attemptRepository.findByAttemptCode(attemptCode)
                .orElseThrow(() -> new NoSuchElementException("Attempt not found: " + attemptCode));
    }

    private void assertOwns(ExamTest test, User caller, String guestId) {
        Long userId = caller != null ? caller.getId() : null;
        if (!test.isOwnedBy(userId, guestId)) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "You do not own this test.");
        }
    }

    private void assertAttemptOwns(ExamAttempt attempt, User caller, String guestId) {
        Long userId = caller != null ? caller.getId() : null;
        if (!attempt.isOwnedBy(userId, guestId)) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "You do not own this attempt.");
        }
    }

    // =========================================================
    // INNER HELPER
    // =========================================================

    private static class TopicStatsHolder {
        String topic;
        int totalQuestions, correct, incorrect, unattempted;
        double score, maxScore;
        TopicStatsHolder(String topic) { this.topic = topic; }
    }
}
