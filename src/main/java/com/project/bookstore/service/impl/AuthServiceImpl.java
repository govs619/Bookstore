package com.project.bookstore.service.impl;

import com.project.bookstore.constants.Role;
import com.project.bookstore.dto.auth.AuthResponse;
import com.project.bookstore.dto.auth.RegisterRequest;
import com.project.bookstore.entity.UserEntity;
import com.project.bookstore.exception.DuplicateResourceException;
import com.project.bookstore.exception.ResourceNotFoundException;
import com.project.bookstore.mapper.AuthMapper;
import com.project.bookstore.repository.UserRepository;
import com.project.bookstore.service.AuthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


@Service
@RequiredArgsConstructor
@Slf4j
public class AuthServiceImpl implements AuthService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthMapper authMapper;

    @Override
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        log.info("Attempting to register new user");

        if (userRepository.existsByEmail(request.getEmail())) {
            log.warn("Attempted registration with an existing email");
            throw new DuplicateResourceException("User already exists with email: " + request.getEmail());
        }

        UserEntity user = UserEntity.builder()
                .name(request.getName())
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword()))
                .role(Role.USER)
                .build();

        UserEntity savedUser = userRepository.save(user);

        log.info("User registered successfully with id: {}", savedUser.getId());

        return authMapper.toRegistrationResponse(savedUser);
    }

    @Override
    public AuthResponse login(String email) {

        log.info("Attempting to log in user with email: {}", email);
        UserEntity user = userRepository.findByEmail(email).orElseThrow(() -> {
                    log.warn("User not found with email: {}", email);
                    return new ResourceNotFoundException("User not found with email: " + email);
                }
        );

        log.info("Login successful for user id: {}", user.getId());

        return authMapper.toLoginResponse(user);
    }
}
