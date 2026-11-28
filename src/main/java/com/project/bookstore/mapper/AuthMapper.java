package com.project.bookstore.mapper;

import com.project.bookstore.dto.auth.AuthResponse;
import com.project.bookstore.entity.UserEntity;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface AuthMapper {
    @Mapping(
            target = "message",
            constant = "User registered successfully"
    )
    AuthResponse toRegistrationResponse(UserEntity user);

    @Mapping(
            target = "message",
            constant = "Login successful"
    )
    AuthResponse toLoginResponse(UserEntity user);
}
