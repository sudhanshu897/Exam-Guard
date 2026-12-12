package com.examguard.cbt.controller;

import com.examguard.cbt.dto.auth.MessageResponse;
import com.examguard.cbt.dto.test.AttemptSummaryDto;
import com.examguard.cbt.dto.test.CreateTestRequest;
import com.examguard.cbt.dto.test.FullResultResponse;
import com.examguard.cbt.dto.test.TestSummaryDto;
import com.examguard.cbt.model.User;
import com.examguard.cbt.repository.UserRepository;
import com.examguard.cbt.security.services.UserDetailsImpl;
import com.examguard.cbt.service.AdminService;
import com.examguard.cbt.service.StudentService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasAuthority('ROLE_ADMIN')")
@CrossOrigin(origins = "*")
public class AdminController {

    private final AdminService adminService;
    private final StudentService studentService;
    private final UserRepository userRepository;

    public AdminController(AdminService adminService, StudentService studentService, UserRepository userRepository) {
        this.adminService = adminService;
        this.studentService = studentService;
        this.userRepository = userRepository;
    }

    /**
     * Upload an MCQ PDF and automatically convert it into a CBT test
     */
    @PostMapping("/tests/upload")
    public ResponseEntity<?> uploadTestPdf(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "title", required = false) String title,
            @RequestParam(value = "category", required = false, defaultValue = "Computer Science") String category,
            @RequestParam(value = "durationMinutes", required = false, defaultValue = "15") int durationMinutes,
            @RequestParam(value = "positiveMarks", required = false, defaultValue = "1.0") double positiveMarks,
            @RequestParam(value = "negativeMarks", required = false, defaultValue = "0.0") double negativeMarks,
            @RequestParam(value = "proctorMode", required = false, defaultValue = "strict") String proctorMode,
            @AuthenticationPrincipal UserDetailsImpl userDetails) {

        if (file == null || file.isEmpty()) {
            return ResponseEntity.badRequest().body(MessageResponse.error("Please upload a valid non-empty PDF file."));
        }

        try {
            User admin = userDetails != null ? userRepository.findById(userDetails.getId()).orElse(null) : null;
            TestSummaryDto created = adminService.createTestFromPdf(
                    file, title, category, durationMinutes, positiveMarks, negativeMarks, proctorMode, admin
            );
            return ResponseEntity.ok(created);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(MessageResponse.error(e.getMessage()));
        } catch (IOException e) {
            return ResponseEntity.internalServerError().body(MessageResponse.error("Error studying PDF: " + e.getMessage()));
        }
    }

    /**
     * Create a test manually with structured questions
     */
    @PostMapping("/tests")
    public ResponseEntity<?> createTest(
            @RequestBody CreateTestRequest request,
            @AuthenticationPrincipal UserDetailsImpl userDetails) {
        try {
            User admin = userRepository.findById(userDetails.getId()).orElse(null);
            TestSummaryDto created = adminService.createTestManually(request, admin);
            return ResponseEntity.ok(created);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(MessageResponse.error(e.getMessage()));
        }
    }

    /**
     * Get all tests created in the system
     */
    @GetMapping("/tests")
    public ResponseEntity<List<TestSummaryDto>> getAllTests() {
        return ResponseEntity.ok(adminService.getAllTests());
    }

    /**
     * Toggle test active / disabled status
     */
    @PutMapping("/tests/{testId}/toggle")
    public ResponseEntity<TestSummaryDto> toggleTest(@PathVariable Long testId) {
        return ResponseEntity.ok(adminService.toggleTestStatus(testId));
    }

    /**
     * Delete test
     */
    @DeleteMapping("/tests/{testId}")
    public ResponseEntity<?> deleteTest(@PathVariable Long testId) {
        adminService.deleteTest(testId);
        return ResponseEntity.ok(MessageResponse.ok("Test deleted successfully"));
    }

    /**
     * Get all student exam attempts & proctoring records
     */
    @GetMapping("/attempts")
    public ResponseEntity<List<AttemptSummaryDto>> getAttempts(@RequestParam(value = "testId", required = false) Long testId) {
        return ResponseEntity.ok(adminService.getAdminAttempts(testId));
    }

    /**
     * Get detailed scorecard & proctoring audit for any student attempt
     */
    @GetMapping("/attempts/{attemptCode}")
    public ResponseEntity<FullResultResponse> getAttemptDetails(
            @PathVariable String attemptCode,
            @AuthenticationPrincipal UserDetailsImpl userDetails) {
        User admin = userDetails != null ? userRepository.findById(userDetails.getId()).orElse(null) : null;
        return ResponseEntity.ok(studentService.getFullResult(attemptCode, admin));
    }

    /**
     * Admin dashboard summary statistics
     */
    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getStats() {
        return ResponseEntity.ok(adminService.getAdminDashboardStats());
    }
}
