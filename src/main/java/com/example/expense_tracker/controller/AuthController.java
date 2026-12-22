package com.example.expense_tracker.controller;

import com.example.expense_tracker.dto.LoginRequest;
import com.example.expense_tracker.dto.RegisterRequest;
import com.example.expense_tracker.dto.AuthTokenResponse;
import com.example.expense_tracker.dto.RefreshTokenRequest;
import com.example.expense_tracker.jwt.JwtUtil;
import com.example.expense_tracker.model.User;
import com.example.expense_tracker.repository.UserRepository;

import jakarta.validation.Valid;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Locale;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    public AuthController(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtUtil jwtUtil) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
    }

    // =====================================================
    // Register User
    // =====================================================

    @PostMapping("/register")
    public ResponseEntity<String> registerUser(
            @Valid @RequestBody RegisterRequest request,
            BindingResult bindingResult) {

        if (bindingResult.hasErrors()) {
            return text(HttpStatus.BAD_REQUEST, firstError(bindingResult));
        }

        String email = normalizeEmail(request.email());

        if (userRepository.findByEmail(email).isPresent()) {
            return text(HttpStatus.CONFLICT, "Email already exists!");
        }

        User user = new User();
        user.setName(request.name().trim());
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(request.password()));

        try {
            userRepository.save(user);
        } catch (DataIntegrityViolationException exception) {
            // Two people registering the same email at the same moment
            return text(HttpStatus.CONFLICT, "Email already exists!");
        }

        return text(HttpStatus.CREATED, "User registered successfully!");
    }

    // =====================================================
    // Login User
    // =====================================================

    @PostMapping("/login")
    public ResponseEntity<?> loginUser(
            @Valid @RequestBody LoginRequest request,
            BindingResult bindingResult) {

        if (bindingResult.hasErrors()) {
            return text(HttpStatus.BAD_REQUEST, firstError(bindingResult));
        }

        String email = normalizeEmail(request.email());

        User existingUser = userRepository.findByEmail(email).orElse(null);

        // Same message for "no such user" and "wrong password" so that
        // attackers cannot find out which emails are registered.
        if (existingUser == null
                || !passwordEncoder.matches(
                        request.password(),
                        existingUser.getPassword())) {

            return text(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }

        return ResponseEntity.ok(tokenResponse(existingUser.getEmail()));
        }

        @PostMapping("/refresh")
        public ResponseEntity<?> refreshToken(
            @Valid @RequestBody RefreshTokenRequest request) {
        if (!jwtUtil.validateRefreshToken(request.refreshToken())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(java.util.Map.of("message", "Refresh token is invalid or expired"));
        }

        String email = jwtUtil.extractEmail(request.refreshToken());
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(java.util.Map.of("message", "Refresh token is invalid or expired"));
        }

        return ResponseEntity.ok(tokenResponse(user.getEmail()));
    }

    // =====================================================
    // Helpers
    // =====================================================

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String firstError(BindingResult bindingResult) {
        String message = bindingResult
                .getAllErrors()
                .get(0)
                .getDefaultMessage();

        return message == null ? "Invalid request" : message;
    }

    private ResponseEntity<String> text(HttpStatus status, String body) {
        return ResponseEntity
                .status(status)
                .contentType(MediaType.TEXT_PLAIN)
                .body(body);
    }

    private AuthTokenResponse tokenResponse(String email) {
        return new AuthTokenResponse(
                jwtUtil.generateToken(email),
                jwtUtil.generateRefreshToken(email));
    }
}