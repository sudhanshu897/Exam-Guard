package com.examguard.cbt.service;

import com.examguard.cbt.dto.test.AttemptSummaryDto;
import com.examguard.cbt.dto.test.CreateTestRequest;
import com.examguard.cbt.dto.test.TestSummaryDto;
import com.examguard.cbt.model.ExamAttempt;
import com.examguard.cbt.model.ExamQuestion;
import com.examguard.cbt.model.ExamTest;
import com.examguard.cbt.model.Question;
import com.examguard.cbt.model.User;
import com.examguard.cbt.repository.ExamAttemptRepository;
import com.examguard.cbt.repository.ExamTestRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class AdminService {

    private final ExamTestRepository testRepository;
    private final ExamAttemptRepository attemptRepository;
    private final PdfParserService pdfParserService;

    public AdminService(ExamTestRepository testRepository,
                        ExamAttemptRepository attemptRepository,
                        PdfParserService pdfParserService) {
        this.testRepository = testRepository;
        this.attemptRepository = attemptRepository;
        this.pdfParserService = pdfParserService;
    }

    @Transactional
    public TestSummaryDto createTestFromPdf(MultipartFile file, String title, String category,
                                            int durationMinutes, double posMarks, double negMarks,
                                            String proctorMode, User admin) throws IOException {
        String extractedText = pdfParserService.extractTextFromPdf(file);
        List<Question> rawQuestions = pdfParserService.parseMcqs(extractedText);

        if (rawQuestions.isEmpty()) {
            throw new IllegalArgumentException("No MCQ questions could be parsed from the PDF.");
        }

        List<ExamQuestion> questions = pdfParserService.convertToExamQuestions(rawQuestions);

        String testTitle = (title != null && !title.trim().isEmpty())
                ? title.trim()
                : (file.getOriginalFilename() != null ? file.getOriginalFilename().replaceFirst("[.][^.]+$", "") : "PDF Assessment");

        ExamTest test = new ExamTest(
                testTitle,
                "Extracted from PDF: " + (file.getOriginalFilename() != null ? file.getOriginalFilename() : "document"),
                category != null && !category.trim().isEmpty() ? category.trim() : "Computer Science",
                durationMinutes > 0 ? durationMinutes : 15,
                posMarks > 0 ? posMarks : 1.0,
                negMarks >= 0 ? negMarks : 0.0,
                proctorMode != null ? proctorMode : "strict",
                admin
        );
        test.setQuestions(questions);

        ExamTest saved = testRepository.save(test);
        return mapToTestSummary(saved);
    }

    @Transactional
    public TestSummaryDto createTestManually(CreateTestRequest request, User admin) {
        if (request.getTitle() == null || request.getTitle().trim().isEmpty()) {
            throw new IllegalArgumentException("Test title is required.");
        }
        if (request.getQuestions() == null || request.getQuestions().isEmpty()) {
            throw new IllegalArgumentException("At least one question is required.");
        }

        ExamTest test = new ExamTest(
                request.getTitle().trim(),
                request.getDescription() != null ? request.getDescription().trim() : "",
                request.getCategory() != null ? request.getCategory().trim() : "General",
                request.getDurationMinutes() > 0 ? request.getDurationMinutes() : 10,
                request.getPositiveMarks() > 0 ? request.getPositiveMarks() : 1.0,
                request.getNegativeMarks() >= 0 ? request.getNegativeMarks() : 0.0,
                request.getProctorMode() != null ? request.getProctorMode() : "strict",
                admin
        );

        List<ExamQuestion> questions = new ArrayList<>();
        for (int i = 0; i < request.getQuestions().size(); i++) {
            CreateTestRequest.QuestionItem item = request.getQuestions().get(i);
            questions.add(new ExamQuestion(
                    i + 1,
                    item.getQuestion(),
                    item.getTopic() != null ? item.getTopic() : "General",
                    item.getOptions(),
                    item.getCorrectAnswer(),
                    item.getExplanation()
            ));
        }
        test.setQuestions(questions);

        ExamTest saved = testRepository.save(test);
        return mapToTestSummary(saved);
    }

    public List<TestSummaryDto> getAllTests() {
        return testRepository.findAll().stream()
                .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                .map(this::mapToTestSummary)
                .collect(Collectors.toList());
    }

    public ExamTest getTestById(Long testId) {
        return testRepository.findById(testId)
                .orElseThrow(() -> new NoSuchElementException("Test not found with id: " + testId));
    }

    @Transactional
    public void deleteTest(Long testId) {
        testRepository.deleteById(testId);
    }

    @Transactional
    public TestSummaryDto toggleTestStatus(Long testId) {
        ExamTest test = getTestById(testId);
        test.setActive(!test.isActive());
        testRepository.save(test);
        return mapToTestSummary(test);
    }

    public List<AttemptSummaryDto> getAdminAttempts(Long testId) {
        List<ExamAttempt> attempts;
        if (testId != null) {
            ExamTest test = getTestById(testId);
            attempts = attemptRepository.findByTestOrderBySubmittedAtDesc(test);
        } else {
            attempts = attemptRepository.findAllByOrderBySubmittedAtDesc();
        }

        return attempts.stream()
                .map(this::mapToAttemptSummary)
                .collect(Collectors.toList());
    }

    public Map<String, Object> getAdminDashboardStats() {
        List<ExamTest> tests = testRepository.findAll();
        List<ExamAttempt> attempts = attemptRepository.findAll();

        int totalQuestions = tests.stream().mapToInt(t -> t.getQuestions().size()).sum();
        long totalViolations = attempts.stream().mapToLong(ExamAttempt::getTabSwitchCount).sum();
        long cleanAttempts = attempts.stream().filter(a -> a.getTabSwitchCount() == 0).count();

        Map<String, Object> stats = new HashMap<>();
        stats.put("totalTests", tests.size());
        stats.put("totalQuestions", totalQuestions);
        stats.put("totalAttempts", attempts.size());
        stats.put("totalViolations", totalViolations);
        stats.put("cleanAttempts", cleanAttempts);
        stats.put("cleanIntegrityRate", attempts.isEmpty() ? 100.0 : Math.round(((double) cleanAttempts / attempts.size()) * 1000.0) / 10.0);

        return stats;
    }

    public TestSummaryDto mapToTestSummary(ExamTest test) {
        TestSummaryDto dto = new TestSummaryDto();
        dto.setId(test.getId());
        dto.setTitle(test.getTitle());
        dto.setDescription(test.getDescription());
        dto.setCategory(test.getCategory());
        dto.setDurationMinutes(test.getDurationMinutes());
        dto.setPositiveMarks(test.getPositiveMarks());
        dto.setNegativeMarks(test.getNegativeMarks());
        dto.setProctorMode(test.getProctorMode());
        dto.setQuestionCount(test.getQuestions() != null ? test.getQuestions().size() : 0);
        dto.setAttemptCount(attemptRepository.countByTest(test));
        dto.setCreatedByName(test.getCreatedBy() != null ? test.getCreatedBy().getFullName() : "Admin");
        dto.setCreatedAt(test.getCreatedAt());
        dto.setActive(test.isActive());
        return dto;
    }

    public AttemptSummaryDto mapToAttemptSummary(ExamAttempt attempt) {
        AttemptSummaryDto dto = new AttemptSummaryDto();
        dto.setId(attempt.getId());
        dto.setAttemptCode(attempt.getAttemptCode());
        dto.setTestId(attempt.getTest().getId());
        dto.setTestTitle(attempt.getTest().getTitle());
        dto.setCategory(attempt.getTest().getCategory());
        dto.setStudentName(attempt.getStudent().getFullName());
        dto.setStudentUsername(attempt.getStudent().getUsername());
        dto.setTotalScore(attempt.getTotalScore());
        dto.setMaxMarks(attempt.getMaxMarks());
        dto.setPercentage(attempt.getPercentage());
        dto.setAccuracy(attempt.getAccuracy());
        dto.setTimeSpentSeconds(attempt.getTimeSpentSeconds());
        long m = attempt.getTimeSpentSeconds() / 60;
        long s = attempt.getTimeSpentSeconds() % 60;
        dto.setTimeSpentFormatted(String.format("%02d:%02d", m, s));
        dto.setTabSwitchCount(attempt.getTabSwitchCount());
        dto.setIntegrityStatus(attempt.getIntegrityStatus());
        dto.setStatus(attempt.getStatus());
        dto.setAutoSubmitted(attempt.isAutoSubmitted());
        dto.setSubmitReason(attempt.getSubmitReason());
        dto.setStartedAt(attempt.getStartedAt());
        dto.setSubmittedAt(attempt.getSubmittedAt());
        return dto;
    }
}
