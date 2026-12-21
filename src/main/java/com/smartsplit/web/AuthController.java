package com.smartsplit.web;

import com.smartsplit.dto.auth.AuthResponse;
import com.smartsplit.dto.auth.LoginRequest;
import com.smartsplit.dto.auth.RegisterRequest;
import com.smartsplit.dto.auth.UserResponse;
import com.smartsplit.repo.UserRepository;
import com.smartsplit.security.CurrentUserService;
import com.smartsplit.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication")
public class AuthController {

    private final AuthService authService;
    private final CurrentUserService currentUserService;
    private final UserRepository userRepository;

    public AuthController(
            AuthService authService,
            CurrentUserService currentUserService,
            UserRepository userRepository
    ) {
        this.authService = authService;
        this.currentUserService = currentUserService;
        this.userRepository = userRepository;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @SecurityRequirements
    @Operation(summary = "Register a new user and return a JWT")
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/login")
    @SecurityRequirements
    @Operation(summary = "Login and return a JWT")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @GetMapping("/me")
    @Operation(summary = "Return the currently authenticated user")
    public UserResponse me() {
        return userRepository.findById(currentUserService.requireUserId())
                .map(authService::toUserResponse)
                .orElseThrow();
    }
}
