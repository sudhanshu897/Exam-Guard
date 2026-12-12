package com.examguard.cbt.controller;

import com.examguard.cbt.dto.*;
import com.examguard.cbt.model.ExamSession;
import com.examguard.cbt.model.Question;
import com.examguard.cbt.service.ExamService;
import com.examguard.cbt.service.PdfParserService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/exam")
@CrossOrigin(origins = "*")
public class ExamController {

    private final PdfParserService pdfParserService;
    private final ExamService examService;

    public ExamController(PdfParserService pdfParserService, ExamService examService) {
        this.pdfParserService = pdfParserService;
        this.examService = examService;
    }

    /**
     * Upload an MCQ PDF file, extract questions and create a new exam session
     */
    @PostMapping("/upload")
    public ResponseEntity<?> uploadPdf(@RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "File is empty"));
        }

        try {
            String extractedText = pdfParserService.extractTextFromPdf(file);
            List<Question> questions = pdfParserService.parseMcqs(extractedText);

            if (questions.isEmpty()) {
                return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                        .body(Map.of("error", "Could not automatically identify MCQs in this PDF. Please verify format."));
            }

            String originalName = file.getOriginalFilename();
            String title = originalName != null ? originalName.replaceFirst("[.][^.]+$", "") : "PDF Assessment";

            ExamSession session = examService.createSession(title, questions);
            return ResponseEntity.ok(session);
        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to parse PDF: " + e.getMessage()));
        }
    }

    /**
     * Load built-in sample tests (CS or Aptitude)
     */
    @PostMapping("/sample/{type}")
    public ResponseEntity<ExamSession> loadSample(@PathVariable("type") String type) {
        String title = "aptitude".equalsIgnoreCase(type) ? "General Aptitude Test" : "Computer Science & Programming";
        List<Question> questions = examService.getSampleQuestions(type);
        ExamSession session = examService.createSession(title, questions);
        return ResponseEntity.ok(session);
    }

    /**
     * Parse raw pasted MCQ text
     */
    @PostMapping("/paste")
    public ResponseEntity<?> parsePastedText(@RequestBody Map<String, String> payload) {
        String text = payload.get("text");
        if (text == null || text.trim().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Text cannot be empty"));
        }

        List<Question> questions = pdfParserService.parseMcqs(text);
        if (questions.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                    .body(Map.of("error", "Could not detect questions. Please verify format (e.g. 1. ... A) ... B) ... Ans: B)."));
        }

        ExamSession session = examService.createSession("Custom Assessment", questions);
        return ResponseEntity.ok(session);
    }

    /**
     * Update session parameters (duration, marking scheme, candidate name, proctor strictness)
     */
    @PostMapping("/{sessionId}/config")
    public ResponseEntity<?> updateConfig(@PathVariable("sessionId") String sessionId,
                                          @RequestBody ExamConfigDto config) {
        examService.updateConfig(sessionId, config);
        return ResponseEntity.ok(Map.of("message", "Configuration updated successfully"));
    }

    /**
     * Start the exam session
     */
    @PostMapping("/{sessionId}/start")
    public ResponseEntity<?> startExam(@PathVariable("sessionId") String sessionId) {
        examService.startExam(sessionId);
        return ResponseEntity.ok(Map.of("message", "Exam started", "sessionId", sessionId));
    }

    /**
     * Anti-Cheating Endpoint: Client reports a tab switch or window focus loss in real-time
     */
    @PostMapping("/{sessionId}/violation")
    public ResponseEntity<?> reportViolation(@PathVariable("sessionId") String sessionId,
                                             @RequestBody TabViolationRequest request) {
        Map<String, Object> violationResult = examService.registerViolation(sessionId, request);
        return ResponseEntity.ok(violationResult);
    }

    /**
     * Submit exam answers and calculate final marks & proctoring report
     */
    @PostMapping("/{sessionId}/submit")
    public ResponseEntity<?> submitExam(@PathVariable("sessionId") String sessionId,
                                        @RequestBody ExamSubmitDto submitDto) {
        ExamResultDto result = examService.submitExam(sessionId, submitDto);
        if (result == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(result);
    }

    /**
     * Get exam scorecard and full integrity audit log
     */
    @GetMapping("/{sessionId}/results")
    public ResponseEntity<?> getResults(@PathVariable("sessionId") String sessionId) {
        ExamResultDto result = examService.getResults(sessionId);
        if (result == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(result);
    }
}
