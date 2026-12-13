package com.examguard.cbt.controller;

import com.examguard.cbt.dto.auth.AuthResponse;
import com.examguard.cbt.dto.auth.LoginRequest;
import com.examguard.cbt.dto.auth.MessageResponse;
import com.examguard.cbt.dto.auth.SignupRequest;
import com.examguard.cbt.model.User;
import com.examguard.cbt.repository.ExamAttemptRepository;
import com.examguard.cbt.repository.ExamTestRepository;
import com.examguard.cbt.repository.UserRepository;
import com.examguard.cbt.security.GuestFilter;
import com.examguard.cbt.security.jwt.JwtUtils;
import com.examguard.cbt.security.services.UserDetailsImpl;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin(origins = "*", maxAge = 3600)
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final UserRepository userRepository;
    private final ExamAttemptRepository attemptRepository;
    private final ExamTestRepository testRepository;
    private final PasswordEncoder encoder;
    private final JwtUtils jwtUtils;

    public AuthController(AuthenticationManager authenticationManager,
                          UserRepository userRepository,
                          ExamAttemptRepository attemptRepository,
                          ExamTestRepository testRepository,
                          PasswordEncoder encoder,
                          JwtUtils jwtUtils) {
        this.authenticationManager = authenticationManager;
        this.userRepository = userRepository;
        this.attemptRepository = attemptRepository;
        this.testRepository = testRepository;
        this.encoder = encoder;
        this.jwtUtils = jwtUtils;
    }

    @PostMapping("/login")
    @Transactional
    public ResponseEntity<?> authenticateUser(@RequestBody LoginRequest loginRequest,
                                              HttpServletRequest request) {
        if (loginRequest.getUsername() == null || loginRequest.getPassword() == null) {
            return ResponseEntity.badRequest().body(MessageResponse.error("Username and password are required"));
        }

        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        loginRequest.getUsername().trim(), loginRequest.getPassword()));

        SecurityContextHolder.getContext().setAuthentication(authentication);
        String jwt = jwtUtils.generateJwtToken(authentication);
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();

        // Migrate guest data to this account
        migrateGuestData(GuestFilter.getGuestId(request), userDetails.getId());

        return ResponseEntity.ok(new AuthResponse(
                jwt, userDetails.getId(), userDetails.getUsername(),
                userDetails.getEmail(), userDetails.getFullName()
        ));
    }

    @PostMapping("/signup")
    @Transactional
    public ResponseEntity<?> registerUser(@RequestBody SignupRequest req,
                                          HttpServletRequest request) {
        if (req.getUsername() == null || req.getUsername().trim().isEmpty() ||
            req.getPassword() == null || req.getPassword().trim().isEmpty()) {
            return ResponseEntity.badRequest().body(MessageResponse.error("Username and password cannot be empty"));
        }
        if (userRepository.existsByUsername(req.getUsername().trim())) {
            return ResponseEntity.badRequest().body(MessageResponse.error("Username is already taken"));
        }

        String email = (req.getEmail() != null && !req.getEmail().trim().isEmpty())
                ? req.getEmail().trim()
                : req.getUsername().trim() + "@examguard.local";

        if (userRepository.existsByEmail(email)) {
            return ResponseEntity.badRequest().body(MessageResponse.error("Email is already in use"));
        }

        String fullName = (req.getFullName() != null && !req.getFullName().trim().isEmpty())
                ? req.getFullName().trim() : req.getUsername().trim();

        User user = new User(req.getUsername().trim(), email, encoder.encode(req.getPassword()), fullName);
        userRepository.save(user);

        // Auto-login
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(req.getUsername().trim(), req.getPassword()));
        SecurityContextHolder.getContext().setAuthentication(authentication);
        String jwt = jwtUtils.generateJwtToken(authentication);
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();

        // Migrate any guest data to the new account
        migrateGuestData(GuestFilter.getGuestId(request), userDetails.getId());

        return ResponseEntity.ok(new AuthResponse(
                jwt, userDetails.getId(), userDetails.getUsername(),
                userDetails.getEmail(), userDetails.getFullName()
        ));
    }

    @GetMapping("/me")
    public ResponseEntity<?> getCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
            return ResponseEntity.status(401).body(MessageResponse.error("Not authenticated"));
        }
        UserDetailsImpl ud = (UserDetailsImpl) auth.getPrincipal();
        return ResponseEntity.ok(new AuthResponse("", ud.getId(), ud.getUsername(), ud.getEmail(), ud.getFullName()));
    }

    // ---- Guest data migration ----

    /**
     * Re-links all attempts and tests that were created under a guest_id to the
     * newly authenticated user.  Called on both login and signup.
     */
    private void migrateGuestData(String guestId, Long userId) {
        if (guestId == null || guestId.isBlank()) return;
        User user = userRepository.findById(userId).orElse(null);
        if (user == null) return;

        // Migrate attempts
        attemptRepository.findByGuestIdOrderBySubmittedAtDesc(guestId).forEach(a -> {
            if (a.getStudent() == null) {
                a.setStudent(user);
                a.setGuestId(null);
                attemptRepository.save(a);
            }
        });

        // Migrate tests
        testRepository.findByCreatedByGuestIdOrderByCreatedAtDesc(guestId).forEach(t -> {
            if (t.getCreatedBy() == null) {
                t.setCreatedBy(user);
                t.setCreatedByGuestId(null);
                testRepository.save(t);
            }
        });
    }
}
