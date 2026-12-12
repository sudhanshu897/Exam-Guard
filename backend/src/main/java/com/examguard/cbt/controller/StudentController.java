package com.examguard.cbt.controller;

import com.examguard.cbt.dto.TabViolationRequest;
import com.examguard.cbt.dto.auth.MessageResponse;
import com.examguard.cbt.dto.test.*;
import com.examguard.cbt.model.User;
import com.examguard.cbt.repository.UserRepository;
import com.examguard.cbt.security.services.UserDetailsImpl;
import com.examguard.cbt.service.StudentService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api/student")
@PreAuthorize("hasAuthority('ROLE_STUDENT')")
@CrossOrigin(origins = "*")
public class StudentController {

    private final StudentService studentService;
    private final UserRepository userRepository;

    public StudentController(StudentService studentService, UserRepository userRepository) {
        this.studentService = studentService;
        this.userRepository = userRepository;
    }

    /**
     * Browse all active CBT examinations
     */
    @GetMapping("/tests")
    public ResponseEntity<List<TestSummaryDto>> getAvailableTests() {
        return ResponseEntity.ok(studentService.getAvailableTests());
    }

    /**
     * Start a new exam attempt (returns test questions without revealing answer keys)
     */
    @PostMapping("/tests/{testId}/start")
    public ResponseEntity<?> startTest(
            @PathVariable Long testId,
            @AuthenticationPrincipal UserDetailsImpl userDetails) {
        try {
            User student = userRepository.findById(userDetails.getId()).orElse(null);
            StudentTestViewDto testView = studentService.startAttempt(testId, student);
            return ResponseEntity.ok(testView);
        } catch (IllegalStateException | NoSuchElementException e) {
            return ResponseEntity.badRequest().body(MessageResponse.error(e.getMessage()));
        }
    }

    /**
     * Anti-Cheating Endpoint: Reports tab switch / focus loss in real-time
     */
    @PostMapping("/attempts/{attemptCode}/violation")
    public ResponseEntity<Map<String, Object>> reportTabViolation(
            @PathVariable String attemptCode,
            @RequestBody TabViolationRequest request) {
        Map<String, Object> result = studentService.recordTabViolation(
                attemptCode, request.getType(), request.getDescription()
        );
        return ResponseEntity.ok(result);
    }

    /**
     * Final exam submission: evaluates score, accuracy, and topic-wise breakdown
     */
    @PostMapping("/attempts/{attemptCode}/submit")
    public ResponseEntity<?> submitAttempt(
            @PathVariable String attemptCode,
            @RequestBody StudentSubmitRequest request,
            @AuthenticationPrincipal UserDetailsImpl userDetails) {
        try {
            User student = userRepository.findById(userDetails.getId()).orElse(null);
            FullResultResponse response = studentService.submitAttempt(attemptCode, request, student);
            return ResponseEntity.ok(response);
        } catch (NoSuchElementException e) {
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * View candidate's own past attempts history
     */
    @GetMapping("/attempts")
    public ResponseEntity<List<AttemptSummaryDto>> getMyAttempts(
            @AuthenticationPrincipal UserDetailsImpl userDetails) {
        User student = userRepository.findById(userDetails.getId()).orElse(null);
        return ResponseEntity.ok(studentService.getMyAttempts(student));
    }

    /**
     * View detailed scorecard for a specific attempt
     */
    @GetMapping("/attempts/{attemptCode}")
    public ResponseEntity<?> getAttemptResult(
            @PathVariable String attemptCode,
            @AuthenticationPrincipal UserDetailsImpl userDetails) {
        try {
            User student = userRepository.findById(userDetails.getId()).orElse(null);
            FullResultResponse response = studentService.getFullResult(attemptCode, student);
            return ResponseEntity.ok(response);
        } catch (NoSuchElementException e) {
            return ResponseEntity.notFound().build();
        }
    }
}
