package com.quickcash.security;

import com.quickcash.config.SecurityConfig;
import com.quickcash.controller.StaffApplicationController;
import com.quickcash.dto.StaffApplicationResponse;
import com.quickcash.entity.Role;
import com.quickcash.entity.StaffApplication;
import com.quickcash.service.StaffApplicationService;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.context.support.WithMockUser;

import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(StaffApplicationController.class)
@Import(SecurityConfig.class)
class StaffApplicationSecurityTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private StaffApplicationService service;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    void publicCanSubmitStaffApplication() throws Exception {

        StaffApplication application = new StaffApplication();

        application.id = 10L;
        application.fullName = "Test Collector";
        application.email = "staff@test.com";
        application.phone = "0771234567";
        application.nic = "200012345678";
        application.requestedRole = Role.COLLECTOR;

        when(service.submit(any()))
                .thenReturn(
                        StaffApplicationResponse.from(application)
                );

        mvc.perform(
                        post("/api/auth/staff-applications")
                                .contentType("application/json")
                                .content("""
                                {
                                    "fullName": "Test Collector",
                                    "email": "staff@test.com",
                                    "phone": "0771234567",
                                    "nic": "200012345678",
                                    "requestedRole": "COLLECTOR",
                                    "password": "TestPassword123!"
                                }
                                """)
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void invalidApplicationReturnsBadRequest() throws Exception {

        mvc.perform(
                        post("/api/auth/staff-applications")
                                .contentType("application/json")
                                .content("{}")
                )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @Test
    @WithMockUser(
            username = "owner@test.com",
            roles = "OWNER"
    )
    void ownerCanViewApplications() throws Exception {

        when(service.getApplications(
                "owner@test.com",
                StaffApplication.Status.PENDING
        )).thenReturn(List.of());

        mvc.perform(
                        get("/api/owner/staff-applications")
                                .param("status", "PENDING")
                )
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "MANAGER")
    void managerCannotViewApplications() throws Exception {

        mvc.perform(
                        get("/api/owner/staff-applications")
                )
                .andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }

    @Test
    @WithMockUser(roles = "COLLECTOR")
    void collectorCannotApproveApplication() throws Exception {

        mvc.perform(
                        patch("/api/owner/staff-applications/10/decision")
                                .contentType("application/json")
                                .content("""
                                {
                                    "status": "APPROVED",
                                    "reason": "Verified",
                                    "identityVerified": true
                                }
                                """)
                )
                .andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }

    @Test
    @WithMockUser(roles = "BORROWER")
    void borrowerCannotViewApplications() throws Exception {

        mvc.perform(
                        get("/api/owner/staff-applications")
                )
                .andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }
}