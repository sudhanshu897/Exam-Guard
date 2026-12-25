package com.examguard.cbt.controller;

import com.examguard.cbt.dto.auth.LoginRequest;
import com.examguard.cbt.dto.auth.MessageResponse;
import com.examguard.cbt.security.jwt.JwtUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@CrossOrigin(origins = "*", maxAge = 3600)
public class AdminController {

    private final PasswordEncoder passwordEncoder;
    private final JwtUtils jwtUtils;

    @Value("${examguard.admin.username:admin}")
    private String adminUsername;

    @Value("${examguard.admin.password:}")
    private String adminPasswordHash;

    public AdminController(PasswordEncoder passwordEncoder, JwtUtils jwtUtils) {
        this.passwordEncoder = passwordEncoder;
        this.jwtUtils = jwtUtils;
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest req) {
        if (adminPasswordHash == null || adminPasswordHash.isBlank()) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(MessageResponse.error("Admin login is not configured. Set EXAMGUARD_ADMIN_PASSWORD (BCrypt hash)."));
        }
        if (!isBcryptHash(adminPasswordHash)) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(MessageResponse.error("EXAMGUARD_ADMIN_PASSWORD must be a BCrypt hash."));
        }
        if (req == null || req.getUsername() == null || req.getPassword() == null) {
            return ResponseEntity.badRequest()
                    .body(MessageResponse.error("Username and password are required."));
        }
        if (!req.getUsername().trim().equals(adminUsername)
                || !passwordEncoder.matches(req.getPassword(), adminPasswordHash)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(MessageResponse.error("Invalid admin credentials."));
        }

        String token = jwtUtils.generateAdminJwtToken(adminUsername);
        return ResponseEntity.ok(Map.of(
                "token", token,
                "username", adminUsername,
                "role", "ROLE_ADMIN"
        ));
    }

    @GetMapping("/me")
    public ResponseEntity<?> me(Authentication auth) {
        return ResponseEntity.ok(Map.of(
                "username", auth.getName(),
                "role", "ROLE_ADMIN"
        ));
    }

    private static boolean isBcryptHash(String value) {
        return value.startsWith("$2a$") || value.startsWith("$2b$") || value.startsWith("$2y$");
    }
}
