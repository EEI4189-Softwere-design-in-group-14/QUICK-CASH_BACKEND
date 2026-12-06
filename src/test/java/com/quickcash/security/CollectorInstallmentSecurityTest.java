package com.quickcash.security;

import com.quickcash.config.SecurityConfig;
import com.quickcash.controller.CollectorInstallmentController;
import com.quickcash.service.CollectorInstallmentService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.context.support.WithMockUser;

import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(
        controllers = CollectorInstallmentController.class
)
@Import(SecurityConfig.class)
class CollectorInstallmentSecurityTest {

    private static final String URL =
            "/api/collector/loans/10/installments";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private CollectorInstallmentService installmentService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    @WithMockUser(
            username = "collector@test.com",
            roles = "COLLECTOR"
    )
    void collectorCanReadAssignedSchedule() throws Exception {

        when(installmentService.getInstallments(
                10L,
                "collector@test.com"
        )).thenReturn(List.of());

        mvc.perform(get(URL))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        verify(installmentService).getInstallments(
                10L,
                "collector@test.com"
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "OWNER",
            "MANAGER",
            "BORROWER"
    })
    void otherRolesCannotAccessSchedule(
            String role
    ) throws Exception {

        mvc.perform(
                get(URL).with(
                        user("test@example.test").roles(role)
                )
        ).andExpect(status().isForbidden());

        verifyNoInteractions(installmentService);
    }

    @Test
    void requestWithoutAuthenticationIsRejected()
            throws Exception {

        mvc.perform(get(URL))
                .andExpect(status().isForbidden());

        verifyNoInteractions(installmentService);
    }

    @Test
    @WithMockUser(
            username = "collector@test.com",
            roles = "COLLECTOR"
    )
    void unauthorizedLoanReturnsNotFound()
            throws Exception {

        when(installmentService.getInstallments(
                10L,
                "collector@test.com"
        )).thenThrow(
                new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Assigned loan not found"
                )
        );

        mvc.perform(get(URL))
                .andExpect(status().isNotFound());
    }
}