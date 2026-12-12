package com.examguard.cbt.service;

import com.examguard.cbt.dto.test.*;
import com.examguard.cbt.model.*;
import com.examguard.cbt.repository.ExamAttemptRepository;
import com.examguard.cbt.repository.ExamTestRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class StudentService {

    private final ExamTestRepository testRepository;
    private final ExamAttemptRepository attemptRepository;
    private final AdminService adminService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public StudentService(ExamTestRepository testRepository,
                          ExamAttemptRepository attemptRepository,
                          AdminService adminService) {
        this.testRepository = testRepository;
        this.attemptRepository = attemptRepository;
        this.adminService = adminService;
    }

    public List<TestSummaryDto> getAvailableTests() {
        return testRepository.findByActiveTrueOrderByCreatedAtDesc().stream()
                .map(adminService::mapToTestSummary)
                .collect(Collectors.toList());
    }

    @Transactional
    public StudentTestViewDto startAttempt(Long testId, User student) {
        ExamTest test = testRepository.findById(testId)
                .orElseThrow(() -> new NoSuchElementException("Test not found with id: " + testId));

        if (!test.isActive()) {
            throw new IllegalStateException("This exam is currently not active.");
        }

        String attemptCode = UUID.randomUUID().toString();
        ExamAttempt attempt = new ExamAttempt();
        attempt.setAttemptCode(attemptCode);
        attempt.setTest(test);
        attempt.setStudent(student);
        attempt.setTotalQuestions(test.getQuestions().size());
        attempt.setMaxMarks(test.getQuestions().size() * test.getPositiveMarks());
        attempt.setStatus("IN_PROGRESS");
        attempt.setStartedAt(LocalDateTime.now());
        attemptRepository.save(attempt);

        StudentTestViewDto view = new StudentTestViewDto();
        view.setAttemptCode(attemptCode);
        view.setTestId(test.getId());
        view.setTitle(test.getTitle());
        view.setCategory(test.getCategory());
        view.setDurationMinutes(test.getDurationMinutes());
        view.setPositiveMarks(test.getPositiveMarks());
        view.setNegativeMarks(test.getNegativeMarks());
        view.setProctorMode(test.getProctorMode());

        List<StudentTestViewDto.StudentQuestionItem> questionViews = test.getQuestions().stream()
                .map(q -> new StudentTestViewDto.StudentQuestionItem(
                        q.getId(),
                        q.getQuestionNumber(),
                        q.getQuestion(),
                        q.getTopic(),
                        q.getOptions()
                ))
                .collect(Collectors.toList());

        view.setQuestions(questionViews);
        return view;
    }

    @Transactional
    public Map<String, Object> recordTabViolation(String attemptCode, String type, String description) {
        ExamAttempt attempt = attemptRepository.findByAttemptCode(attemptCode)
                .orElseThrow(() -> new NoSuchElementException("Attempt not found with code: " + attemptCode));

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
            attempt.setSubmitReason("Auto-submitted: Tab switch violation during strict proctoring");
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
    public FullResultResponse submitAttempt(String attemptCode, StudentSubmitRequest req, User student) {
        ExamAttempt attempt = attemptRepository.findByAttemptCode(attemptCode)
                .orElseThrow(() -> new NoSuchElementException("Attempt not found with code: " + attemptCode));

        ExamTest test = attempt.getTest();
        attempt.setSubmittedAt(LocalDateTime.now());
        attempt.setTimeSpentSeconds(req.getTimeSpentSeconds() > 0 ? req.getTimeSpentSeconds() : 0);

        if (!"AUTO_SUBMITTED_VIOLATION".equals(attempt.getStatus())) {
            attempt.setStatus("COMPLETED");
            attempt.setSubmitReason(req.getReason() != null ? req.getReason() : "MANUAL");
            attempt.setAutoSubmitted("TAB_SWITCH".equalsIgnoreCase(req.getReason()) || "TIMEOUT".equalsIgnoreCase(req.getReason()));
        }

        Map<Long, Integer> answers = req.getAnswers() != null ? req.getAnswers() : new HashMap<>();

        try {
            attempt.setAnswersJson(objectMapper.writeValueAsString(answers));
        } catch (Exception e) {
            attempt.setAnswersJson("{}");
        }

        // Calculate scores and topic breakdown
        int correct = 0;
        int incorrect = 0;
        int unattempted = 0;
        double rawScore = 0.0;

        Map<String, TopicStatsHolder> topicStats = new HashMap<>();

        for (ExamQuestion q : test.getQuestions()) {
            String topic = q.getTopic() != null ? q.getTopic() : "General";
            topicStats.putIfAbsent(topic, new TopicStatsHolder(topic));
            TopicStatsHolder holder = topicStats.get(topic);
            holder.totalQuestions++;

            Integer userChoice = answers.get(q.getId());
            boolean isAttempted = (userChoice != null);
            boolean isCorrect = isAttempted && (userChoice == q.getCorrectAnswer());

            if (isCorrect) {
                correct++;
                rawScore += test.getPositiveMarks();
                holder.correct++;
                holder.score += test.getPositiveMarks();
            } else if (isAttempted) {
                incorrect++;
                rawScore -= Math.abs(test.getNegativeMarks());
                holder.incorrect++;
                holder.score -= Math.abs(test.getNegativeMarks());
            } else {
                unattempted++;
                holder.unattempted++;
            }
            holder.maxScore += test.getPositiveMarks();
        }

        double maxMarks = test.getQuestions().size() * test.getPositiveMarks();
        double finalScore = Math.max(0.0, Math.round(rawScore * 100.0) / 100.0);
        double percentage = maxMarks > 0 ? Math.round((finalScore / maxMarks) * 1000.0) / 10.0 : 0.0;
        double accuracy = (correct + incorrect) > 0 ? Math.round(((double) correct / (correct + incorrect)) * 1000.0) / 10.0 : 0.0;

        attempt.setCorrectCount(correct);
        attempt.setIncorrectCount(incorrect);
        attempt.setUnattemptedCount(unattempted);
        attempt.setAttemptedCount(correct + incorrect);
        attempt.setMaxMarks(maxMarks);
        attempt.setTotalScore(finalScore);
        attempt.setPercentage(percentage);
        attempt.setAccuracy(accuracy);

        if (attempt.getTabSwitchCount() == 0) {
            attempt.setIntegrityStatus("CLEAN");
        } else if (!"DISQUALIFIED".equals(attempt.getIntegrityStatus())) {
            attempt.setIntegrityStatus("FLAGGED");
        }

        // Topic Analysis DTO list
        List<TopicAnalysisDto> topicAnalysisList = new ArrayList<>();
        for (TopicStatsHolder h : topicStats.values()) {
            double acc = (h.correct + h.incorrect) > 0 ? Math.round(((double) h.correct / (h.correct + h.incorrect)) * 1000.0) / 10.0 : 0.0;
            topicAnalysisList.add(new TopicAnalysisDto(
                    h.topic,
                    h.totalQuestions,
                    h.correct,
                    h.incorrect,
                    h.unattempted,
                    Math.max(0.0, Math.round(h.score * 100.0) / 100.0),
                    h.maxScore,
                    acc
            ));
        }

        try {
            attempt.setTopicBreakdownJson(objectMapper.writeValueAsString(topicAnalysisList));
        } catch (Exception e) {
            attempt.setTopicBreakdownJson("[]");
        }

        attemptRepository.save(attempt);
        return buildFullResultResponse(attempt, answers, topicAnalysisList);
    }

    public List<AttemptSummaryDto> getMyAttempts(User student) {
        return attemptRepository.findByStudentOrderBySubmittedAtDesc(student).stream()
                .map(adminService::mapToAttemptSummary)
                .collect(Collectors.toList());
    }

    public FullResultResponse getFullResult(String attemptCode, User user) {
        ExamAttempt attempt = attemptRepository.findByAttemptCode(attemptCode)
                .orElseThrow(() -> new NoSuchElementException("Attempt not found with code: " + attemptCode));

        Map<Long, Integer> answers = new HashMap<>();
        try {
            if (attempt.getAnswersJson() != null) {
                answers = objectMapper.readValue(attempt.getAnswersJson(), new TypeReference<Map<Long, Integer>>() {});
            }
        } catch (Exception e) {
            answers = new HashMap<>();
        }

        List<TopicAnalysisDto> topicAnalysisList = new ArrayList<>();
        try {
            if (attempt.getTopicBreakdownJson() != null) {
                topicAnalysisList = objectMapper.readValue(attempt.getTopicBreakdownJson(), new TypeReference<List<TopicAnalysisDto>>() {});
            }
        } catch (Exception e) {
            topicAnalysisList = new ArrayList<>();
        }

        return buildFullResultResponse(attempt, answers, topicAnalysisList);
    }

    private FullResultResponse buildFullResultResponse(ExamAttempt attempt, Map<Long, Integer> answers, List<TopicAnalysisDto> topicAnalysisList) {
        FullResultResponse response = new FullResultResponse();
        response.setAttempt(adminService.mapToAttemptSummary(attempt));
        response.setTopicAnalysis(topicAnalysisList);
        response.setViolations(attempt.getViolations());

        List<FullResultResponse.QuestionReviewItem> reviews = new ArrayList<>();
        ExamTest test = attempt.getTest();

        for (int i = 0; i < test.getQuestions().size(); i++) {
            ExamQuestion q = test.getQuestions().get(i);
            Integer userChoice = answers.get(q.getId());
            boolean isAttempted = (userChoice != null);
            boolean isCorrect = isAttempted && (userChoice == q.getCorrectAnswer());

            double marksEarned = isCorrect ? test.getPositiveMarks()
                    : (isAttempted ? -Math.abs(test.getNegativeMarks()) : 0.0);

            FullResultResponse.QuestionReviewItem item = new FullResultResponse.QuestionReviewItem();
            item.setQuestionNumber(i + 1);
            item.setQuestionId(q.getId());
            item.setQuestion(q.getQuestion());
            item.setTopic(q.getTopic());
            item.setOptions(q.getOptions());
            item.setSelectedOption(userChoice);
            item.setCorrectOption(q.getCorrectAnswer());
            item.setAttempted(isAttempted);
            item.setCorrect(isCorrect);
            item.setMarksEarned(marksEarned);
            item.setExplanation(q.getExplanation());
            reviews.add(item);
        }

        response.setQuestionReviews(reviews);
        return response;
    }

    private static class TopicStatsHolder {
        String topic;
        int totalQuestions = 0;
        int correct = 0;
        int incorrect = 0;
        int unattempted = 0;
        double score = 0.0;
        double maxScore = 0.0;

        TopicStatsHolder(String topic) { this.topic = topic; }
    }
}
