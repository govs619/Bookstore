package com.project.bookstore.service;

import com.project.bookstore.dto.auth.AuthResponse;
import com.project.bookstore.dto.auth.RegisterRequest;

public interface AuthService {

    AuthResponse register(RegisterRequest request);

    AuthResponse login(String email);
}
