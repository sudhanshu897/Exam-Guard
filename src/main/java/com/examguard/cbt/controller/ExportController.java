package com.examguard.cbt.controller;

import com.examguard.cbt.model.ExamAttempt;
import com.examguard.cbt.model.ExamTest;
import com.examguard.cbt.repository.ExamAttemptRepository;
import com.examguard.cbt.repository.ExamTestRepository;
import com.examguard.cbt.service.ExportService;
import com.lowagie.text.DocumentException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.List;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api/export")
@CrossOrigin(origins = "*")
public class ExportController {

    private final ExportService exportService;
    private final ExamAttemptRepository attemptRepository;
    private final ExamTestRepository testRepository;

    public ExportController(ExportService exportService,
                            ExamAttemptRepository attemptRepository,
                            ExamTestRepository testRepository) {
        this.exportService = exportService;
        this.attemptRepository = attemptRepository;
        this.testRepository = testRepository;
    }

    /**
     * Download certified PDF Scorecard for an attempt
     */
    @GetMapping("/pdf/{attemptCode}")
    public ResponseEntity<byte[]> downloadScorecardPdf(@PathVariable String attemptCode) {
        ExamAttempt attempt = attemptRepository.findByAttemptCode(attemptCode)
                .orElseThrow(() -> new NoSuchElementException("Attempt not found with code: " + attemptCode));

        try {
            byte[] pdfBytes = exportService.generateScorecardPdf(attempt);
            String filename = "Scorecard-" + attempt.getStudent().getUsername() + "-" + attempt.getAttemptCode().substring(0, 8) + ".pdf";

            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                    .contentType(MediaType.APPLICATION_PDF)
                    .body(pdfBytes);
        } catch (DocumentException e) {
            return ResponseEntity.internalServerError().build();
        }
    }

    /**
     * Download Excel (.xlsx) report for a specific test
     */
    @GetMapping("/excel/test/{testId}")
    public ResponseEntity<byte[]> downloadTestExcel(@PathVariable Long testId) {
        ExamTest test = testRepository.findById(testId)
                .orElseThrow(() -> new NoSuchElementException("Test not found with id: " + testId));

        List<ExamAttempt> attempts = attemptRepository.findByTestOrderBySubmittedAtDesc(test);

        try {
            byte[] excelBytes = exportService.generateAttemptsExcel(attempts, test.getTitle());
            String safeTitle = test.getTitle().replaceAll("[^a-zA-Z0-9.-]", "_");
            String filename = "Results-" + safeTitle + ".xlsx";

            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                    .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                    .body(excelBytes);
        } catch (IOException e) {
            return ResponseEntity.internalServerError().build();
        }
    }

    /**
     * Download Excel (.xlsx) report for all student attempts
     */
    @GetMapping("/excel/all")
    public ResponseEntity<byte[]> downloadAllAttemptsExcel() {
        List<ExamAttempt> attempts = attemptRepository.findAllByOrderBySubmittedAtDesc();

        try {
            byte[] excelBytes = exportService.generateAttemptsExcel(attempts, "All Exam Attempts");
            String filename = "All-Exam-Results.xlsx";

            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                    .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                    .body(excelBytes);
        } catch (IOException e) {
            return ResponseEntity.internalServerError().build();
        }
    }
}
