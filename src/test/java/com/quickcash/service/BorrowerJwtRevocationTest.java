package com.quickcash.service;

import com.quickcash.security.JwtService;
import com.quickcash.repository.UserRepository;
import com.quickcash.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.security.core.userdetails.UserDetails;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BorrowerJwtRevocationTest {
    @Test void passwordChangeRevokesPreviouslyIssuedBorrowerToken(){
        JwtService jwt=new JwtService();
        UserRepository users=mock(UserRepository.class);
        User persisted=new User();persisted.setEmail("borrower@example.test");persisted.setAuthVersion(0);
        when(users.findByEmail("borrower@example.test")).thenReturn(Optional.of(persisted));
        ReflectionTestUtils.setField(jwt,"jwtSecret","test-only-key-for-unit-tests-abcdefghijklmnopqrstuvwxyz123456");
        ReflectionTestUtils.setField(jwt,"jwtExpiration",60000L);
        ReflectionTestUtils.setField(jwt,"userRepository",users);
        UserDetails borrower=org.springframework.security.core.userdetails.User.withUsername("borrower@example.test")
            .password("unused").roles("BORROWER").build();
        String oldToken=jwt.generateToken(borrower);
        assertTrue(jwt.isTokenValid(oldToken,borrower));
        persisted.setAuthVersion(1);
        assertFalse(jwt.isTokenValid(oldToken,borrower));
        String freshToken=jwt.generateToken(borrower);
        assertTrue(jwt.isTokenValid(freshToken,borrower));
    }
}
