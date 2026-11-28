package com.project.bookstore.dto.auth;

import com.project.bookstore.constants.Role;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class AuthResponse {
    private Long id;
    private String name;
    private String email;
    private Role role;
    private String message;
}
