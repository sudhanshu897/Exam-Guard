package com.examguard.cbt.controller;

import com.examguard.cbt.dto.auth.AuthResponse;
import com.examguard.cbt.dto.auth.LoginRequest;
import com.examguard.cbt.dto.auth.MessageResponse;
import com.examguard.cbt.dto.auth.SignupRequest;
import com.examguard.cbt.model.Role;
import com.examguard.cbt.model.User;
import com.examguard.cbt.repository.UserRepository;
import com.examguard.cbt.security.jwt.JwtUtils;
import com.examguard.cbt.security.services.UserDetailsImpl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin(origins = "*", maxAge = 3600)
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final UserRepository userRepository;
    private final PasswordEncoder encoder;
    private final JwtUtils jwtUtils;

    public AuthController(AuthenticationManager authenticationManager,
                          UserRepository userRepository,
                          PasswordEncoder encoder,
                          JwtUtils jwtUtils) {
        this.authenticationManager = authenticationManager;
        this.userRepository = userRepository;
        this.encoder = encoder;
        this.jwtUtils = jwtUtils;
    }

    @PostMapping("/login")
    public ResponseEntity<?> authenticateUser(@RequestBody LoginRequest loginRequest) {
        if (loginRequest.getUsername() == null || loginRequest.getPassword() == null) {
            return ResponseEntity.badRequest().body(MessageResponse.error("Username and password are required"));
        }

        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(loginRequest.getUsername().trim(), loginRequest.getPassword()));

        SecurityContextHolder.getContext().setAuthentication(authentication);
        String jwt = jwtUtils.generateJwtToken(authentication);

        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        String role = userDetails.getAuthorities().iterator().next().getAuthority();

        return ResponseEntity.ok(new AuthResponse(
                jwt,
                userDetails.getId(),
                userDetails.getUsername(),
                userDetails.getEmail(),
                userDetails.getFullName(),
                role
        ));
    }

    @PostMapping("/signup")
    public ResponseEntity<?> registerUser(@RequestBody SignupRequest signUpRequest) {
        if (signUpRequest.getUsername() == null || signUpRequest.getUsername().trim().isEmpty() ||
            signUpRequest.getPassword() == null || signUpRequest.getPassword().trim().isEmpty()) {
            return ResponseEntity.badRequest().body(MessageResponse.error("Username and password cannot be empty"));
        }

        if (userRepository.existsByUsername(signUpRequest.getUsername().trim())) {
            return ResponseEntity.badRequest().body(MessageResponse.error("Error: Username is already taken!"));
        }

        String email = signUpRequest.getEmail() != null && !signUpRequest.getEmail().trim().isEmpty()
                ? signUpRequest.getEmail().trim()
                : signUpRequest.getUsername().trim() + "@examguard.local";

        if (userRepository.existsByEmail(email)) {
            return ResponseEntity.badRequest().body(MessageResponse.error("Error: Email is already in use!"));
        }

        Role role = Role.ROLE_STUDENT;
        if (signUpRequest.getRole() != null && "ADMIN".equalsIgnoreCase(signUpRequest.getRole().trim())) {
            role = Role.ROLE_ADMIN;
        }

        String fullName = signUpRequest.getFullName() != null && !signUpRequest.getFullName().trim().isEmpty()
                ? signUpRequest.getFullName().trim()
                : signUpRequest.getUsername().trim();

        User user = new User(
                signUpRequest.getUsername().trim(),
                email,
                encoder.encode(signUpRequest.getPassword()),
                fullName,
                role
        );

        userRepository.save(user);

        // Auto login after signup
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(signUpRequest.getUsername().trim(), signUpRequest.getPassword()));

        SecurityContextHolder.getContext().setAuthentication(authentication);
        String jwt = jwtUtils.generateJwtToken(authentication);
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();

        return ResponseEntity.ok(new AuthResponse(
                jwt,
                userDetails.getId(),
                userDetails.getUsername(),
                userDetails.getEmail(),
                userDetails.getFullName(),
                role.name()
        ));
    }

    @GetMapping("/me")
    public ResponseEntity<?> getCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
            return ResponseEntity.status(401).body(MessageResponse.error("Not authenticated"));
        }

        UserDetailsImpl userDetails = (UserDetailsImpl) auth.getPrincipal();
        String role = userDetails.getAuthorities().iterator().next().getAuthority();

        return ResponseEntity.ok(new AuthResponse(
                "", // token not needed on /me
                userDetails.getId(),
                userDetails.getUsername(),
                userDetails.getEmail(),
                userDetails.getFullName(),
                role
        ));
    }
}
