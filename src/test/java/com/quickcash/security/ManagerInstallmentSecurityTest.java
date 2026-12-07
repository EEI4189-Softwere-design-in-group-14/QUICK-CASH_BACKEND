package com.quickcash.security;

import com.quickcash.config.SecurityConfig;
import com.quickcash.controller.ManagerInstallmentController;
import com.quickcash.service.ManagerInstallmentService;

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
        controllers = ManagerInstallmentController.class
)
@Import(SecurityConfig.class)
class ManagerInstallmentSecurityTest {

    private static final String URL =
            "/api/manager/loans/10/installments";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ManagerInstallmentService installmentService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    @WithMockUser(
            username = "manager@test.com",
            roles = "MANAGER"
    )
    void managerCanReadSchedule() throws Exception {

        when(installmentService.getInstallments(10L))
                .thenReturn(List.of());

        mvc.perform(get(URL))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        verify(installmentService)
                .getInstallments(10L);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "OWNER",
            "COLLECTOR",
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
            username = "manager@test.com",
            roles = "MANAGER"
    )
    void invalidLoanReturnsNotFound()
            throws Exception {

        when(installmentService.getInstallments(10L))
                .thenThrow(
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Loan not found"
                        )
                );

        mvc.perform(get(URL))
                .andExpect(status().isNotFound());
    }
}