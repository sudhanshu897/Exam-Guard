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
        String extractedText = pdfParserService.extractTextFromPdf(file);
        List<Question> rawQuestions = pdfParserService.parseMcqs(extractedText);

        if (rawQuestions.isEmpty()) {
            throw new IllegalArgumentException("No MCQ questions could be parsed from the PDF.");
        }

        List<ExamQuestion> questions = pdfParserService.convertToExamQuestions(rawQuestions);

        String testTitle = (title != null && !title.trim().isEmpty())
                ? title.trim()
                : (file.getOriginalFilename() != null
                        ? file.getOriginalFilename().replaceFirst("[.][^.]+$", "")
                        : "PDF Assessment");

        ExamTest test = new ExamTest(
                testTitle,
                "Extracted from PDF: " + (file.getOriginalFilename() != null ? file.getOriginalFilename() : "document"),
                category != null && !category.trim().isEmpty() ? category.trim() : "General",
                durationMinutes > 0 ? durationMinutes : 15,
                posMarks > 0 ? posMarks : 1.0,
                negMarks >= 0 ? negMarks : 0.0,
                proctorMode != null ? proctorMode : "strict",
                owner,
                owner == null ? guestId : null
        );
        test.setQuestions(questions);
        return mapToTestSummary(testRepository.save(test));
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
        ExamTest test = getTestByIdOrThrow(testId);
        if (!test.isActive()) throw new IllegalStateException("This exam is currently not active.");

        ExamAttempt attempt = new ExamAttempt();
        attempt.setAttemptCode(UUID.randomUUID().toString());
        attempt.setTest(test);
        if (student != null) {
            attempt.setStudent(student);
        } else {
            attempt.setGuestId(guestId);
        }
        attempt.setTotalQuestions(test.getQuestions().size());
        attempt.setMaxMarks(test.getQuestions().size() * test.getPositiveMarks());
        attempt.setStatus("IN_PROGRESS");
        attempt.setStartedAt(LocalDateTime.now());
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
        view.setQuestions(test.getQuestions().stream()
                .map(q -> new StudentTestViewDto.StudentQuestionItem(
                        q.getId(), q.getQuestionNumber(), q.getQuestion(), q.getTopic(), q.getOptions()))
                .collect(Collectors.toList()));
        return view;
    }

    @Transactional
    public Map<String, Object> recordTabViolation(String attemptCode, String type, String description,
                                                   User caller, String guestId) {
        ExamAttempt attempt = getAttemptOrThrow(attemptCode);
        assertAttemptOwns(attempt, caller, guestId);

        Map<String, Object> response = new HashMap<>();
        if (!"IN_PROGRESS".equals(attempt.getStatus())) {
            response.put("error", "Exam is not in progress.");
            response.put("autoSubmitted", attempt.isAutoSubmitted());
            response.put("tabSwitchCount", attempt.getTabSwitchCount());
            return response;
        }

        attempt.setTabSwitchCount(attempt.getTabSwitchCount() + 1);
        String timestamp = new SimpleDateFormat("hh:mm:ss a").format(new Date());
        ViolationRecord record = new ViolationRecord(
                attempt.getTabSwitchCount(),
                type != null ? type : "TAB_SWITCH",
                timestamp,
                description != null ? description : "Candidate changed tab or lost focus"
        );
        attempt.getViolations().add(record);

        boolean autoSubmit = false;
        String proctorMode = attempt.getTest().getProctorMode();
        if ("strict".equalsIgnoreCase(proctorMode) || attempt.getTabSwitchCount() > 1) {
            attempt.setStatus("AUTO_SUBMITTED_VIOLATION");
            attempt.setAutoSubmitted(true);
            attempt.setSubmitReason("Auto-submitted: Tab switch violation");
            attempt.setIntegrityStatus("DISQUALIFIED");
            autoSubmit = true;
        } else {
            attempt.setIntegrityStatus("FLAGGED");
        }

        attemptRepository.save(attempt);
        response.put("tabSwitchCount", attempt.getTabSwitchCount());
        response.put("autoSubmitted", autoSubmit);
        response.put("violation", record);
        return response;
    }

    @Transactional
    public FullResultResponse submitAttempt(String attemptCode, StudentSubmitRequest req,
                                             User caller, String guestId) {
        ExamAttempt attempt = getAttemptOrThrow(attemptCode);
        assertAttemptOwns(attempt, caller, guestId);

        ExamTest test = attempt.getTest();
        attempt.setSubmittedAt(LocalDateTime.now());
        attempt.setTimeSpentSeconds(req.getTimeSpentSeconds() > 0 ? req.getTimeSpentSeconds() : 0);

        if (!"AUTO_SUBMITTED_VIOLATION".equals(attempt.getStatus())) {
            attempt.setStatus("COMPLETED");
            attempt.setSubmitReason(req.getReason() != null ? req.getReason() : "MANUAL");
            attempt.setAutoSubmitted("TAB_SWITCH".equalsIgnoreCase(req.getReason())
                    || "TIMEOUT".equalsIgnoreCase(req.getReason()));
        }

        Map<Long, Integer> answers = req.getAnswers() != null ? req.getAnswers() : new HashMap<>();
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
        dto.setAttemptCount(attemptRepository.countByTest(t));
        dto.setCreatedByName(t.getCreatedBy() != null ? t.getCreatedBy().getFullName() : "Guest");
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
