package com.project.bookstore.service.impl;

import com.project.bookstore.constants.Role;
import com.project.bookstore.entity.UserEntity;
import com.project.bookstore.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    private static final String EMAIL = "rahul@example.com";
    private static final String ENCODED_PASSWORD = "$2a$10$encodedPassword";

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private UserServiceImpl userService;

    @Test
    void loadUserByUsernameShouldReturnUserDetails() {

        UserEntity user = createUser(Role.USER);

        when(userRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(user));

        UserDetails result = userService.loadUserByUsername(EMAIL);

        assertEquals(EMAIL, result.getUsername());
        assertEquals(ENCODED_PASSWORD, result.getPassword());
        assertTrue(result.getAuthorities().stream().anyMatch(authority ->
                authority.getAuthority().equals("ROLE_USER")));

        verify(userRepository).findByEmail(EMAIL);
    }

    @Test
    void loadUserByUsernameShouldThrowWhenUserNotFound() {

        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());

        assertThrows(UsernameNotFoundException.class, () -> userService.loadUserByUsername(EMAIL));

        verify(userRepository).findByEmail(EMAIL);
    }

    @Test
    void loadUserByUsernameShouldReturnAdminAuthority() {

        UserEntity admin = createUser(Role.ADMIN);

        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(admin));

        UserDetails result = userService.loadUserByUsername(EMAIL);

        assertTrue(result.getAuthorities().stream().anyMatch(authority ->
                authority.getAuthority().equals("ROLE_ADMIN")));

        verify(userRepository).findByEmail(EMAIL);
    }

    // Helper method

    private UserEntity createUser(Role role) {

        UserEntity user = new UserEntity();
        user.setId(1L);
        user.setName("Rahul");
        user.setEmail(EMAIL);
        user.setPassword(ENCODED_PASSWORD);
        user.setRole(role);

        return user;
    }
}
