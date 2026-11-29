package com.project.bookstore.service.impl;

import com.project.bookstore.dto.auth.AuthResponse;
import com.project.bookstore.dto.auth.RegisterRequest;
import com.project.bookstore.constants.Role;
import com.project.bookstore.entity.UserEntity;
import com.project.bookstore.exception.DuplicateResourceException;
import com.project.bookstore.exception.ResourceNotFoundException;
import com.project.bookstore.mapper.AuthMapper;
import com.project.bookstore.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    private static final String EMAIL = "rahul@example.com";
    private static final String RAW_PASSWORD = "rahul@123";
    private static final String ENCODED_PASSWORD = "encoded-password";

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuthMapper authMapper;

    @InjectMocks
    private AuthServiceImpl authService;

    @Test
    void registerShouldCreateUserWithUserRoleAndEncodedPassword() {

        RegisterRequest request = createRegisterRequest();

        AuthResponse response = AuthResponse.builder()
                .id(1L)
                .name("Rahul")
                .email(EMAIL)
                .role(Role.USER)
                .message("User registered successfully")
                .build();

        when(userRepository.existsByEmail(EMAIL)).thenReturn(false);
        when(passwordEncoder.encode(RAW_PASSWORD)).thenReturn(ENCODED_PASSWORD);
        when(userRepository.save(any(UserEntity.class))).thenAnswer(invocation -> {
            UserEntity saved = invocation.getArgument(0);
            saved.setId(1L);
            return saved;
        });
        when(authMapper.toRegistrationResponse(any(UserEntity.class))).thenReturn(response);

        AuthResponse result = authService.register(request);

        assertEquals(1L, result.id());
        assertEquals(Role.USER, result.role());

        ArgumentCaptor<UserEntity> captor = ArgumentCaptor.forClass(UserEntity.class);
        verify(userRepository).save(captor.capture());
        assertEquals(ENCODED_PASSWORD, captor.getValue().getPassword());
        assertEquals(Role.USER, captor.getValue().getRole());
        assertEquals(EMAIL, captor.getValue().getEmail());

        verify(passwordEncoder).encode(RAW_PASSWORD);
    }

    @Test
    void registerShouldRejectDuplicateEmail() {

        RegisterRequest request = createRegisterRequest();

        when(userRepository.existsByEmail(EMAIL)).thenReturn(true);

        assertThrows(DuplicateResourceException.class, () -> authService.register(request));

        verify(userRepository, never()).save(any(UserEntity.class));
        verifyNoInteractions(passwordEncoder, authMapper);
    }

    @Test
    void loginShouldReturnAuthenticatedUserProfile() {

        UserEntity user = createUser();

        AuthResponse response = AuthResponse.builder()
                .id(1L)
                .name("Rahul")
                .email(EMAIL)
                .role(Role.USER)
                .message("Login successful")
                .build();

        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));

        when(authMapper.toLoginResponse(user)).thenReturn(response);

        AuthResponse result = authService.login(EMAIL);

        assertSame(response, result);
        assertEquals(EMAIL, result.email());
        assertEquals(Role.USER, result.role());

        verify(userRepository).findByEmail(EMAIL);
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void loginShouldThrowExceptionWhenUserNotFound() {

        when(userRepository.findByEmail(EMAIL))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> authService.login(EMAIL)
        );

        verifyNoInteractions(authMapper, passwordEncoder);
    }

    // Test data helpers

    private RegisterRequest createRegisterRequest() {

        RegisterRequest request = new RegisterRequest();
        request.setName("Rahul");
        request.setEmail(EMAIL);
        request.setPassword(RAW_PASSWORD);

        return request;
    }

    private UserEntity createUser() {
        UserEntity user = new UserEntity();
        user.setId(1L);
        user.setName("Rahul");
        user.setEmail(EMAIL);
        user.setPassword(ENCODED_PASSWORD);
        user.setRole(Role.USER);

        return user;
    }
}
