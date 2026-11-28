package com.project.bookstore.dto.auth;

import com.project.bookstore.constants.Role;
import lombok.Builder;

@Builder
public record AuthResponse(Long id, String name, String email, Role role, String message) {
}
