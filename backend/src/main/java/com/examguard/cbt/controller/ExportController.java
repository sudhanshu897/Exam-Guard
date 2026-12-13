package com.examguard.cbt.controller;

import com.examguard.cbt.model.ExamAttempt;
import com.examguard.cbt.model.ExamTest;
import com.examguard.cbt.model.User;
import com.examguard.cbt.repository.ExamAttemptRepository;
import com.examguard.cbt.repository.ExamTestRepository;
import com.examguard.cbt.repository.UserRepository;
import com.examguard.cbt.security.GuestFilter;
import com.examguard.cbt.security.services.UserDetailsImpl;
import com.examguard.cbt.service.ExportService;
import com.lowagie.text.DocumentException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
    private final UserRepository userRepository;

    public ExportController(ExportService exportService,
                            ExamAttemptRepository attemptRepository,
                            ExamTestRepository testRepository,
                            UserRepository userRepository) {
        this.exportService = exportService;
        this.attemptRepository = attemptRepository;
        this.testRepository = testRepository;
        this.userRepository = userRepository;
    }

    @GetMapping("/pdf/{attemptCode}")
    public ResponseEntity<byte[]> downloadScorecardPdf(
            @PathVariable String attemptCode,
            @AuthenticationPrincipal UserDetailsImpl userDetails,
            HttpServletRequest request) {

        ExamAttempt attempt = attemptRepository.findByAttemptCode(attemptCode)
                .orElseThrow(() -> new NoSuchElementException("Attempt not found: " + attemptCode));

        // Ownership check
        Long userId = userDetails != null ? userDetails.getId() : null;
        String guestId = GuestFilter.getGuestId(request);
        if (!attempt.isOwnedBy(userId, guestId)) {
            return ResponseEntity.status(403).build();
        }

        try {
            byte[] pdfBytes = exportService.generateScorecardPdf(attempt);
            String filename = "Scorecard-" + attempt.getOwnerUsername()
                    + "-" + attempt.getAttemptCode().substring(0, 8) + ".pdf";
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                    .contentType(MediaType.APPLICATION_PDF)
                    .body(pdfBytes);
        } catch (DocumentException e) {
            return ResponseEntity.internalServerError().build();
        }
    }

    @GetMapping("/excel/test/{testId}")
    public ResponseEntity<byte[]> downloadTestExcel(
            @PathVariable Long testId,
            @AuthenticationPrincipal UserDetailsImpl userDetails,
            HttpServletRequest request) {

        ExamTest test = testRepository.findById(testId)
                .orElseThrow(() -> new NoSuchElementException("Test not found: " + testId));

        // Ownership check: only the test owner can export its results
        Long userId = userDetails != null ? userDetails.getId() : null;
        String guestId = GuestFilter.getGuestId(request);
        if (!test.isOwnedBy(userId, guestId)) {
            return ResponseEntity.status(403).build();
        }

        List<ExamAttempt> attempts = attemptRepository.findByTestOrderBySubmittedAtDesc(test);
        try {
            byte[] excelBytes = exportService.generateAttemptsExcel(attempts, test.getTitle());
            String safeTitle = test.getTitle().replaceAll("[^a-zA-Z0-9.-]", "_");
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename=\"Results-" + safeTitle + ".xlsx\"")
                    .contentType(MediaType.parseMediaType(
                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                    .body(excelBytes);
        } catch (IOException e) {
            return ResponseEntity.internalServerError().build();
        }
    }

    @GetMapping("/excel/all")
    public ResponseEntity<byte[]> downloadAllAttemptsExcel() {
        List<ExamAttempt> attempts = attemptRepository.findAllByOrderBySubmittedAtDesc();
        try {
            byte[] excelBytes = exportService.generateAttemptsExcel(attempts, "All Exam Attempts");
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename=\"All-Exam-Results.xlsx\"")
                    .contentType(MediaType.parseMediaType(
                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                    .body(excelBytes);
        } catch (IOException e) {
            return ResponseEntity.internalServerError().build();
        }
    }
}
