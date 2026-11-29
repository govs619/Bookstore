
package com.project.bookstore.controller;

import com.project.bookstore.dto.auth.AuthResponse;
import com.project.bookstore.dto.auth.RegisterRequest;
import com.project.bookstore.constants.Role;
import com.project.bookstore.exception.DuplicateResourceException;
import com.project.bookstore.exception.ResourceNotFoundException;
import com.project.bookstore.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@WithMockUser(username = "admin@bookstore.com", roles = "ADMIN")
class AuthControllerTest {

    private static final String BASE_URL = "/api/v1/auth";
    private static final String EMAIL = "admin@bookstore.com";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    @Test
    void loginShouldReturn200AndAuthenticatedUser() throws Exception {

        when(authService.login(EMAIL))
                .thenReturn(createAuthResponse(
                        1L, EMAIL, Role.ADMIN, "Login successful"
                ));

        mockMvc.perform(get(BASE_URL + "/login"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.email").value(EMAIL))
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.message").value("Login successful"));

        verify(authService).login(EMAIL);
    }

    @Test
    void loginShouldReturn404WhenUserProfileNotFound() throws Exception {

        when(authService.login(EMAIL))
                .thenThrow(new ResourceNotFoundException(
                        "User not found with email: " + EMAIL
                ));

        mockMvc.perform(get(BASE_URL + "/login"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message")
                        .value("User not found with email: " + EMAIL));
    }

    @Test
    void registerShouldReturn201ForValidRequest() throws Exception {

        when(authService.register(any(RegisterRequest.class)))
                .thenReturn(createAuthResponse(
                        2L,
                        "rahul@example.com",
                        Role.USER,
                        "User registered successfully"
                ));

        String requestBody = """
                {
                    "name": "Rahul",
                    "email": "rahul@example.com",
                    "password": "rahul@123"
                }
                """;

        mockMvc.perform(post(BASE_URL + "/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(2))
                .andExpect(jsonPath("$.email")
                        .value("rahul@example.com"))
                .andExpect(jsonPath("$.role").value("USER"));

        verify(authService).register(any(RegisterRequest.class));
    }

    @Test
    void registerShouldReturn409ForDuplicateEmail() throws Exception {

        when(authService.register(any(RegisterRequest.class)))
                .thenThrow(new DuplicateResourceException(
                        "User already exists with email: rahul@example.com"
                ));

        String requestBody = """
                {
                    "name": "Rahul",
                    "email": "rahul@example.com",
                    "password": "rahul@123"
                }
                """;

        mockMvc.perform(post(BASE_URL + "/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message")
                        .value("User already exists with email: rahul@example.com"));
    }

    @Test
    void registerShouldReturn400ForInvalidFields() throws Exception {

        String requestBody = """
                {
                    "name": "Rahul",
                    "email": "invalid-email",
                    "password": "123"
                }
                """;

        mockMvc.perform(post(BASE_URL + "/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.email").exists())
                .andExpect(jsonPath("$.validationErrors.password").exists());

        verifyNoInteractions(authService);
    }

    @Test
    void registerShouldReturn400ForMissingFields() throws Exception {

        mockMvc.perform(post(BASE_URL + "/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.name").exists())
                .andExpect(jsonPath("$.validationErrors.email").exists())
                .andExpect(jsonPath("$.validationErrors.password").exists());

        verifyNoInteractions(authService);
    }

    // Test data helper

    private AuthResponse createAuthResponse(
            Long id,
            String email,
            Role role,
            String message) {

        return AuthResponse.builder()
                .id(id)
                .name("Test User")
                .email(email)
                .role(role)
                .message(message)
                .build();
    }
}
