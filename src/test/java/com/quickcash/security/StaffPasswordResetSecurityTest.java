package com.quickcash.security;

import com.quickcash.config.SecurityConfig;
import com.quickcash.controller.StaffPasswordResetController;
import com.quickcash.service.StaffPasswordResetService;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.context.support.WithMockUser;

import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(StaffPasswordResetController.class)
@Import(SecurityConfig.class)
class StaffPasswordResetSecurityTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private StaffPasswordResetService service;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    @WithMockUser(
            username = "owner@test.com",
            roles = "OWNER"
    )
    void ownerCanRequestReset() throws Exception {

        mvc.perform(
                        post("/api/owner/staff/2/password-reset")
                )
                .andExpect(status().isNoContent());

        verify(service).invite(2L, "owner@test.com");
    }

    @Test
    @WithMockUser(roles = "MANAGER")
    void managerCannotRequestReset() throws Exception {

        mvc.perform(
                        post("/api/owner/staff/2/password-reset")
                )
                .andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }

    @Test
    @WithMockUser(roles = "COLLECTOR")
    void collectorCannotRequestReset() throws Exception {

        mvc.perform(
                        post("/api/owner/staff/2/password-reset")
                )
                .andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }

    @Test
    void publicCanCompleteReset() throws Exception {

        String token = "a".repeat(64);

        mvc.perform(
                        post("/api/auth/staff-password-reset")
                                .contentType("application/json")
                                .content("""
                                {
                                    "token": "%s",
                                    "password": "NewPassword123!"
                                }
                                """.formatted(token))
                )
                .andExpect(status().isNoContent());

        verify(service).complete(
                token,
                "NewPassword123!"
        );
    }

    @Test
    void invalidResetRequestIsRejected()
            throws Exception {

        mvc.perform(
                        post("/api/auth/staff-password-reset")
                                .contentType("application/json")
                                .content("""
                                {
                                    "token": "invalid",
                                    "password": "short"
                                }
                                """)
                )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }
}