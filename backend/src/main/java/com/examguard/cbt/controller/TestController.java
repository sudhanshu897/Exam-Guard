package com.examguard.cbt.controller;

import com.examguard.cbt.dto.TabViolationRequest;
import com.examguard.cbt.dto.auth.MessageResponse;
import com.examguard.cbt.dto.test.*;
import com.examguard.cbt.model.User;
import com.examguard.cbt.repository.UserRepository;
import com.examguard.cbt.security.GuestFilter;
import com.examguard.cbt.security.services.UserDetailsImpl;
import com.examguard.cbt.service.TestService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

/**
 * Unified controller for tests and attempts — no role check, works for guests and logged-in users.
 * Ownership is enforced per-request inside TestService.
 */
@RestController
@CrossOrigin(origins = "*")
public class TestController {

    private final TestService testService;
    private final UserRepository userRepository;

    public TestController(TestService testService, UserRepository userRepository) {
        this.testService = testService;
        this.userRepository = userRepository;
    }

    // =========================================================
    // TESTS
    // =========================================================

    /** Public list of active tests. */
    @GetMapping("/api/tests")
    public ResponseEntity<List<TestSummaryDto>> getActiveTests() {
        return ResponseEntity.ok(testService.getActiveTests());
    }

    /** Tests owned by the caller (guest or user). */
    @GetMapping("/api/tests/mine")
    public ResponseEntity<List<TestSummaryDto>> getMyTests(
            @AuthenticationPrincipal UserDetailsImpl userDetails,
            HttpServletRequest request) {
        User caller = resolveUser(userDetails);
        String guestId = GuestFilter.getGuestId(request);
        return ResponseEntity.ok(testService.getMyTests(caller, guestId));
    }

    /** All tests in the system (useful for dashboard overview). */
    @GetMapping("/api/tests/all")
    public ResponseEntity<List<TestSummaryDto>> getAllTests() {
        return ResponseEntity.ok(testService.getAllTests());
    }

    /** Dashboard stats. */
    @GetMapping("/api/tests/stats")
    public ResponseEntity<Map<String, Object>> getStats() {
        return ResponseEntity.ok(testService.getDashboardStats());
    }

    /** Upload PDF and create test (guest or user). */
    @PostMapping("/api/tests/upload")
    public ResponseEntity<?> uploadTestPdf(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "title", required = false) String title,
            @RequestParam(value = "category", required = false, defaultValue = "General") String category,
            @RequestParam(value = "durationMinutes", required = false, defaultValue = "15") int durationMinutes,
            @RequestParam(value = "positiveMarks", required = false, defaultValue = "1.0") double positiveMarks,
            @RequestParam(value = "negativeMarks", required = false, defaultValue = "0.0") double negativeMarks,
            @RequestParam(value = "proctorMode", required = false, defaultValue = "strict") String proctorMode,
            @AuthenticationPrincipal UserDetailsImpl userDetails,
            HttpServletRequest request) {

        if (file == null || file.isEmpty()) {
            return ResponseEntity.badRequest().body(MessageResponse.error("Please upload a valid non-empty PDF file."));
        }
        try {
            User caller = resolveUser(userDetails);
            String guestId = GuestFilter.getGuestId(request);
            TestSummaryDto created = testService.createTestFromPdf(
                    file, title, category, durationMinutes, positiveMarks, negativeMarks, proctorMode,
                    caller, guestId);
            return ResponseEntity.ok(created);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(MessageResponse.error(e.getMessage()));
        } catch (IOException e) {
            return ResponseEntity.internalServerError()
                    .body(MessageResponse.error("Error reading PDF: " + e.getMessage()));
        }
    }

    /** Toggle active/inactive (owner only). */
    @PutMapping("/api/tests/{testId}/toggle")
    public ResponseEntity<?> toggleTest(
            @PathVariable Long testId,
            @AuthenticationPrincipal UserDetailsImpl userDetails,
            HttpServletRequest request) {
        try {
            User caller = resolveUser(userDetails);
            String guestId = GuestFilter.getGuestId(request);
            return ResponseEntity.ok(testService.toggleTestStatus(testId, caller, guestId));
        } catch (org.springframework.security.access.AccessDeniedException e) {
            return ResponseEntity.status(403).body(MessageResponse.error(e.getMessage()));
        }
    }

    /** Delete test (owner only). */
    @DeleteMapping("/api/tests/{testId}")
    public ResponseEntity<?> deleteTest(
            @PathVariable Long testId,
            @AuthenticationPrincipal UserDetailsImpl userDetails,
            HttpServletRequest request) {
        try {
            User caller = resolveUser(userDetails);
            String guestId = GuestFilter.getGuestId(request);
            testService.deleteTest(testId, caller, guestId);
            return ResponseEntity.ok(MessageResponse.ok("Test deleted successfully"));
        } catch (org.springframework.security.access.AccessDeniedException e) {
            return ResponseEntity.status(403).body(MessageResponse.error(e.getMessage()));
        }
    }

    // =========================================================
    // ATTEMPTS
    // =========================================================

    /** Start an attempt (guest or user). */
    @PostMapping("/api/tests/{testId}/start")
    public ResponseEntity<?> startTest(
            @PathVariable Long testId,
            @AuthenticationPrincipal UserDetailsImpl userDetails,
            HttpServletRequest request) {
        try {
            User caller = resolveUser(userDetails);
            String guestId = GuestFilter.getGuestId(request);
            StudentTestViewDto view = testService.startAttempt(testId, caller, guestId);
            return ResponseEntity.ok(view);
        } catch (IllegalStateException | NoSuchElementException e) {
            return ResponseEntity.badRequest().body(MessageResponse.error(e.getMessage()));
        }
    }

    /** Report tab violation (owner only). */
    @PostMapping("/api/attempts/{attemptCode}/violation")
    public ResponseEntity<?> reportViolation(
            @PathVariable String attemptCode,
            @RequestBody TabViolationRequest req,
            @AuthenticationPrincipal UserDetailsImpl userDetails,
            HttpServletRequest request) {
        try {
            User caller = resolveUser(userDetails);
            String guestId = GuestFilter.getGuestId(request);
            Map<String, Object> result = testService.recordTabViolation(
                    attemptCode, req.getType(), req.getDescription(), caller, guestId);
            return ResponseEntity.ok(result);
        } catch (org.springframework.security.access.AccessDeniedException e) {
            return ResponseEntity.status(403).body(MessageResponse.error(e.getMessage()));
        }
    }

    /** Submit attempt (owner only). */
    @PostMapping("/api/attempts/{attemptCode}/submit")
    public ResponseEntity<?> submitAttempt(
            @PathVariable String attemptCode,
            @RequestBody StudentSubmitRequest req,
            @AuthenticationPrincipal UserDetailsImpl userDetails,
            HttpServletRequest request) {
        try {
            User caller = resolveUser(userDetails);
            String guestId = GuestFilter.getGuestId(request);
            FullResultResponse resp = testService.submitAttempt(attemptCode, req, caller, guestId);
            return ResponseEntity.ok(resp);
        } catch (org.springframework.security.access.AccessDeniedException e) {
            return ResponseEntity.status(403).body(MessageResponse.error(e.getMessage()));
        } catch (NoSuchElementException e) {
            return ResponseEntity.notFound().build();
        }
    }

    /** View result (owner only). */
    @GetMapping("/api/attempts/{attemptCode}")
    public ResponseEntity<?> getAttemptResult(
            @PathVariable String attemptCode,
            @AuthenticationPrincipal UserDetailsImpl userDetails,
            HttpServletRequest request) {
        try {
            User caller = resolveUser(userDetails);
            String guestId = GuestFilter.getGuestId(request);
            FullResultResponse resp = testService.getFullResult(attemptCode, caller, guestId);
            return ResponseEntity.ok(resp);
        } catch (org.springframework.security.access.AccessDeniedException e) {
            return ResponseEntity.status(403).body(MessageResponse.error(e.getMessage()));
        } catch (NoSuchElementException e) {
            return ResponseEntity.notFound().build();
        }
    }

    /** Caller's own attempt history. Requires login (see SecurityConfig). */
    @GetMapping("/api/history/attempts")
    public ResponseEntity<List<AttemptSummaryDto>> getMyAttempts(
            @AuthenticationPrincipal UserDetailsImpl userDetails,
            HttpServletRequest request) {
        User caller = resolveUser(userDetails);
        String guestId = GuestFilter.getGuestId(request);
        return ResponseEntity.ok(testService.getMyAttempts(caller, guestId));
    }

    /** All attempts in system (open — used by leaderboard / export). */
    @GetMapping("/api/attempts")
    public ResponseEntity<List<AttemptSummaryDto>> getAllAttempts(
            @RequestParam(value = "testId", required = false) Long testId) {
        return ResponseEntity.ok(testService.getAllAttempts(testId));
    }

    // =========================================================
    // LEGACY ROUTES — kept so existing app.js calls still work
    // =========================================================

    /** Legacy: /api/admin/tests  → all tests */
    @GetMapping("/api/admin/tests")
    public ResponseEntity<List<TestSummaryDto>> legacyAdminTests() { return getAllTests(); }

    /** Legacy: /api/admin/tests/upload */
    @PostMapping("/api/admin/tests/upload")
    public ResponseEntity<?> legacyAdminUpload(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "title", required = false) String title,
            @RequestParam(value = "category", required = false, defaultValue = "General") String category,
            @RequestParam(value = "durationMinutes", required = false, defaultValue = "15") int durationMinutes,
            @RequestParam(value = "positiveMarks", required = false, defaultValue = "1.0") double positiveMarks,
            @RequestParam(value = "negativeMarks", required = false, defaultValue = "0.0") double negativeMarks,
            @RequestParam(value = "proctorMode", required = false, defaultValue = "strict") String proctorMode,
            @AuthenticationPrincipal UserDetailsImpl userDetails,
            HttpServletRequest request) {
        return uploadTestPdf(file, title, category, durationMinutes, positiveMarks, negativeMarks,
                proctorMode, userDetails, request);
    }

    /** Legacy: /api/admin/tests/{id}/toggle */
    @PutMapping("/api/admin/tests/{testId}/toggle")
    public ResponseEntity<?> legacyToggle(@PathVariable Long testId,
                                           @AuthenticationPrincipal UserDetailsImpl ud,
                                           HttpServletRequest req) {
        return toggleTest(testId, ud, req);
    }

    /** Legacy: /api/admin/tests/{id} DELETE */
    @DeleteMapping("/api/admin/tests/{testId}")
    public ResponseEntity<?> legacyDelete(@PathVariable Long testId,
                                           @AuthenticationPrincipal UserDetailsImpl ud,
                                           HttpServletRequest req) {
        return deleteTest(testId, ud, req);
    }

    /** Legacy: /api/admin/attempts */
    @GetMapping("/api/admin/attempts")
    public ResponseEntity<List<AttemptSummaryDto>> legacyAdminAttempts(
            @RequestParam(value = "testId", required = false) Long testId) {
        return getAllAttempts(testId);
    }

    /** Legacy: /api/admin/attempts/{code} */
    @GetMapping("/api/admin/attempts/{attemptCode}")
    public ResponseEntity<?> legacyAdminAttemptDetail(@PathVariable String attemptCode,
                                                       @AuthenticationPrincipal UserDetailsImpl ud,
                                                       HttpServletRequest req) {
        return getAttemptResult(attemptCode, ud, req);
    }

    /** Legacy: /api/admin/stats */
    @GetMapping("/api/admin/stats")
    public ResponseEntity<Map<String, Object>> legacyAdminStats() { return getStats(); }

    /** Legacy: /api/student/tests */
    @GetMapping("/api/student/tests")
    public ResponseEntity<List<TestSummaryDto>> legacyStudentTests() { return getActiveTests(); }

    /** Legacy: /api/student/tests/{id}/start */
    @PostMapping("/api/student/tests/{testId}/start")
    public ResponseEntity<?> legacyStudentStart(@PathVariable Long testId,
                                                 @AuthenticationPrincipal UserDetailsImpl ud,
                                                 HttpServletRequest req) {
        return startTest(testId, ud, req);
    }

    /** Legacy: /api/student/attempts/{code}/violation */
    @PostMapping("/api/student/attempts/{attemptCode}/violation")
    public ResponseEntity<?> legacyStudentViolation(@PathVariable String attemptCode,
                                                     @RequestBody TabViolationRequest body,
                                                     @AuthenticationPrincipal UserDetailsImpl ud,
                                                     HttpServletRequest req) {
        return reportViolation(attemptCode, body, ud, req);
    }

    /** Legacy: /api/student/attempts/{code}/submit */
    @PostMapping("/api/student/attempts/{attemptCode}/submit")
    public ResponseEntity<?> legacyStudentSubmit(@PathVariable String attemptCode,
                                                  @RequestBody StudentSubmitRequest body,
                                                  @AuthenticationPrincipal UserDetailsImpl ud,
                                                  HttpServletRequest req) {
        return submitAttempt(attemptCode, body, ud, req);
    }

    /** Legacy: /api/student/attempts (history) */
    @GetMapping("/api/student/attempts")
    public ResponseEntity<List<AttemptSummaryDto>> legacyStudentHistory(
            @AuthenticationPrincipal UserDetailsImpl ud,
            HttpServletRequest req) {
        return getMyAttempts(ud, req);
    }

    /** Legacy: /api/student/attempts/{code} */
    @GetMapping("/api/student/attempts/{attemptCode}")
    public ResponseEntity<?> legacyStudentResult(@PathVariable String attemptCode,
                                                  @AuthenticationPrincipal UserDetailsImpl ud,
                                                  HttpServletRequest req) {
        return getAttemptResult(attemptCode, ud, req);
    }

    // =========================================================
    // HELPER
    // =========================================================

    private User resolveUser(UserDetailsImpl userDetails) {
        if (userDetails == null) return null;
        return userRepository.findById(userDetails.getId()).orElse(null);
    }
}
