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
            @RequestParam(value = "uploaderName", required = false) String uploaderName,
            @RequestParam(value = "uploaderEmail", required = false) String uploaderEmail,
            @RequestParam(value = "shuffleQuestions", required = false, defaultValue = "false") boolean shuffleQuestions,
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
                    caller, guestId, uploaderName, uploaderEmail, shuffleQuestions);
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

    /** Start an attempt (guest or user). Accepts optional { candidateName, candidateEmail } body. */
    @PostMapping("/api/tests/{testId}/start")
    public ResponseEntity<?> startTest(
            @PathVariable Long testId,
            @RequestBody(required = false) Map<String, String> body,
            @AuthenticationPrincipal UserDetailsImpl userDetails,
            HttpServletRequest request) {
        try {
            User caller = resolveUser(userDetails);
            String guestId = GuestFilter.getGuestId(request);
            String candidateName = body != null ? body.get("candidateName") : null;
            String candidateEmail = body != null ? body.get("candidateEmail") : null;
            StudentTestViewDto view = testService.startAttempt(testId, caller, guestId, candidateName, candidateEmail);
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
                    attemptCode, req.getType(), req.getDescription(), req.getAwayDurationMillis(), caller, guestId);
            return ResponseEntity.ok(result);
        } catch (org.springframework.security.access.AccessDeniedException e) {
            return ResponseEntity.status(403).body(MessageResponse.error(e.getMessage()));
        }
    }

    /** Persist cumulative away time live during the exam (Page Visibility API). */
    @PostMapping("/api/attempts/{attemptCode}/away")
    public ResponseEntity<?> reportAwayTime(
            @PathVariable String attemptCode,
            @RequestBody Map<String, Object> body,
            @AuthenticationPrincipal UserDetailsImpl userDetails,
            HttpServletRequest request) {
        try {
            User caller = resolveUser(userDetails);
            String guestId = GuestFilter.getGuestId(request);
            long awayMs = 0L;
            if (body != null && body.get("awayDurationMillis") instanceof Number n) {
                awayMs = n.longValue();
            }
            return ResponseEntity.ok(testService.recordAwayTime(attemptCode, awayMs, caller, guestId));
        } catch (org.springframework.security.access.AccessDeniedException e) {
            return ResponseEntity.status(403).body(MessageResponse.error(e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(409).body(MessageResponse.error(e.getMessage()));
        } catch (NoSuchElementException e) {
            return ResponseEntity.notFound().build();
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
        } catch (IllegalStateException e) {
            return ResponseEntity.status(409).body(MessageResponse.error(e.getMessage()));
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
        } catch (IllegalStateException e) {
            return ResponseEntity.status(409).body(MessageResponse.error(e.getMessage()));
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
    // QUESTION EDITOR (owner only)
    // =========================================================

    /** Get all questions with correct answers for the editor — owner only. */
    @GetMapping("/api/tests/{testId}/questions")
    public ResponseEntity<?> getQuestionsForEditor(
            @PathVariable Long testId,
            @AuthenticationPrincipal UserDetailsImpl userDetails,
            HttpServletRequest request) {
        try {
            User caller = resolveUser(userDetails);
            String guestId = GuestFilter.getGuestId(request);
            return ResponseEntity.ok(testService.getQuestionsForEditor(testId, caller, guestId));
        } catch (org.springframework.security.access.AccessDeniedException e) {
            return ResponseEntity.status(403).body(MessageResponse.error(e.getMessage()));
        } catch (NoSuchElementException e) {
            return ResponseEntity.notFound().build();
        }
    }

    /** Replace all questions (edit/add/delete) — owner only. */
    @PutMapping("/api/tests/{testId}/questions")
    public ResponseEntity<?> saveQuestionsFromEditor(
            @PathVariable Long testId,
            @RequestBody List<com.examguard.cbt.dto.test.QuestionEditorItem> items,
            @AuthenticationPrincipal UserDetailsImpl userDetails,
            HttpServletRequest request) {
        try {
            User caller = resolveUser(userDetails);
            String guestId = GuestFilter.getGuestId(request);
            return ResponseEntity.ok(testService.saveQuestionsFromEditor(testId, items, caller, guestId));
        } catch (org.springframework.security.access.AccessDeniedException e) {
            return ResponseEntity.status(403).body(MessageResponse.error(e.getMessage()));
        } catch (NoSuchElementException e) {
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * Apply an answer key to a test — owner only.
     * Accepts JSON body: { "text": "1-B, 2-A, ..." }
     * OR multipart field "file" (plain text file) OR JSON map { "key": { "1": 1, "2": 0, ... } }
     */
    @PostMapping(value = "/api/tests/{testId}/answer-key", consumes = {
            org.springframework.http.MediaType.APPLICATION_JSON_VALUE,
            org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE
    })
    public ResponseEntity<?> applyAnswerKey(
            @PathVariable Long testId,
            @RequestBody(required = false) Map<String, Object> body,
            @RequestParam(value = "file", required = false) org.springframework.web.multipart.MultipartFile file,
            @AuthenticationPrincipal UserDetailsImpl userDetails,
            HttpServletRequest request) {
        try {
            User caller = resolveUser(userDetails);
            String guestId = GuestFilter.getGuestId(request);

            Map<Integer, Integer> keyMap;

            if (file != null && !file.isEmpty()) {
                // TXT file upload: parse content
                String text = new String(file.getBytes(), java.nio.charset.StandardCharsets.UTF_8);
                keyMap = TestService.parseAnswerKeyText(text);
            } else if (body != null && body.containsKey("key")) {
                // JSON map: { "key": { "1": 1, "2": 0 } }
                @SuppressWarnings("unchecked")
                Map<String, Number> raw = (Map<String, Number>) body.get("key");
                keyMap = new java.util.LinkedHashMap<>();
                raw.forEach((k, v) -> {
                    try { keyMap.put(Integer.parseInt(k), v.intValue()); } catch (NumberFormatException ignored) {}
                });
            } else if (body != null && body.containsKey("text")) {
                String text = String.valueOf(body.get("text"));
                keyMap = TestService.parseAnswerKeyText(text);
            } else {
                return ResponseEntity.badRequest()
                        .body(MessageResponse.error("Provide 'text', 'key' JSON map, or upload a TXT file."));
            }

            if (keyMap.isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(MessageResponse.error("No valid answer-key entries found. Expected format: 1-B, 2-A, 3-C"));
            }

            return ResponseEntity.ok(testService.applyAnswerKey(testId, keyMap, caller, guestId));
        } catch (org.springframework.security.access.AccessDeniedException e) {
            return ResponseEntity.status(403).body(MessageResponse.error(e.getMessage()));
        } catch (NoSuchElementException e) {
            return ResponseEntity.notFound().build();
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(MessageResponse.error("Failed to apply answer key: " + e.getMessage()));
        }
    }

    // =========================================================
    // LEGACY STUDENT ROUTES — kept for backward compatibility
    // (All /api/admin/** routes now live exclusively in AdminController with ROLE_ADMIN security.)
    // =========================================================

    /** Legacy: /api/student/tests */
    @GetMapping("/api/student/tests")
    public ResponseEntity<List<TestSummaryDto>> legacyStudentTests() { return getActiveTests(); }

    /** Legacy: /api/student/tests/{id}/start */
    @PostMapping("/api/student/tests/{testId}/start")
    public ResponseEntity<?> legacyStudentStart(@PathVariable Long testId,
                                                 @AuthenticationPrincipal UserDetailsImpl ud,
                                                 HttpServletRequest req) {
        return startTest(testId, null, ud, req);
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
