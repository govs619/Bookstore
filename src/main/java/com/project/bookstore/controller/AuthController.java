package com.project.bookstore.controller;

import com.project.bookstore.dto.auth.AuthResponse;
import com.project.bookstore.dto.auth.RegisterRequest;
import com.project.bookstore.service.AuthService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import static com.project.bookstore.constants.ApiPaths.AUTH;

@RestController
@RequestMapping(AUTH)
@RequiredArgsConstructor
@Slf4j
@Tag(
        name = "Authentication",
        description = "APIs for user registration and login"
)
public class AuthController {
    private final AuthService authService;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        log.info("Received registration request for email: {}", request.getEmail());
        return authService.register(request);
    }

    @GetMapping("/login")
    public AuthResponse login(@AuthenticationPrincipal UserDetails userDetails) {
        log.info("Received login request for user: {}", userDetails.getUsername());
        return authService.login(userDetails.getUsername());
    }
}
