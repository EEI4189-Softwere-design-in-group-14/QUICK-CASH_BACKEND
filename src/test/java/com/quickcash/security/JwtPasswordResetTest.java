package com.quickcash.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

class JwtPasswordResetTest {

    private JwtService jwtService;

    @BeforeEach
    void setUp() {

        jwtService = new JwtService();

        ReflectionTestUtils.setField(
                jwtService,
                "jwtSecret",
                "quickcash-test-secret-key-for-jwt-testing-1234567890"
        );

        ReflectionTestUtils.setField(
                jwtService,
                "jwtExpiration",
                3600000L
        );
    }

    private UserDetails user(String passwordHash) {

        return User.withUsername("collector@test.com")
                .password(passwordHash)
                .roles("COLLECTOR")
                .build();
    }

    @Test
    void currentCredentialsProduceValidToken() {

        UserDetails staff = user("old-password-hash");

        String token = jwtService.generateToken(staff);

        assertTrue(
                jwtService.isTokenValid(token, staff)
        );
    }

    @Test
    void oldTokenIsInvalidAfterPasswordReset() {

        UserDetails oldUser =
                user("old-password-hash");

        String token =
                jwtService.generateToken(oldUser);

        UserDetails updatedUser =
                user("new-password-hash");

        assertFalse(
                jwtService.isTokenValid(
                        token,
                        updatedUser
                )
        );
    }

    @Test
    void newTokenWorksAfterPasswordReset() {

        UserDetails updatedUser =
                user("new-password-hash");

        String newToken =
                jwtService.generateToken(updatedUser);

        assertTrue(
                jwtService.isTokenValid(
                        newToken,
                        updatedUser
                )
        );
    }
}