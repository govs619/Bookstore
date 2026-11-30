package com.project.bookstore.config;

import com.project.bookstore.constants.Role;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

import static com.project.bookstore.constants.ApiPaths.*;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(UserDetailsService userDetailsService, PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        return new ProviderManager(provider);
    }


    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, AuthenticationManager authenticationManager) {

        http.authenticationManager(authenticationManager)
                .csrf(AbstractHttpConfigurer::disable)
                .headers(headers -> headers.frameOptions(HeadersConfigurer.FrameOptionsConfig::sameOrigin))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(H2_CONSOLE).hasRole(Role.ADMIN.name())
                        .requestMatchers(SWAGGER_UI_HTML, SWAGGER_UI, API_DOCS, API_DOCS_ALL).permitAll()
                        .requestMatchers(HttpMethod.POST, AUTH + AUTH_REGISTER).hasRole(Role.ADMIN.name())
                        .requestMatchers(HttpMethod.GET, AUTH + AUTH_LOGIN).hasAnyRole(Role.ADMIN.name(), Role.USER.name())
                        .requestMatchers(HttpMethod.POST, BOOKS).hasRole(Role.ADMIN.name())
                        .requestMatchers(HttpMethod.PUT, BOOKS + "/**").hasRole(Role.ADMIN.name())
                        .requestMatchers(HttpMethod.DELETE, BOOKS + "/**").hasRole(Role.ADMIN.name())
                        .requestMatchers(HttpMethod.GET, BOOKS + "/**").hasAnyRole(Role.ADMIN.name(), Role.USER.name())
                        .requestMatchers(CART, CART + "/**").hasAnyRole(Role.USER.name(), Role.ADMIN.name())
                        .requestMatchers(ORDERS, ORDERS + "/**").hasAnyRole(Role.USER.name(), Role.ADMIN.name())
                        .anyRequest().authenticated()
                )
                .httpBasic(Customizer.withDefaults())
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        return http.build();
    }
}
