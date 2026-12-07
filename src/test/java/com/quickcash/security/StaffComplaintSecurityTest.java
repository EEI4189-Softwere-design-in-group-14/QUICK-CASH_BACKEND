package com.quickcash.security;

import com.quickcash.config.SecurityConfig;
import com.quickcash.controller.StaffComplaintController;
import com.quickcash.dto.StaffComplaintResponse;
import com.quickcash.entity.StaffComplaint;
import com.quickcash.service.StaffComplaintService;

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

@WebMvcTest(StaffComplaintController.class)
@Import(SecurityConfig.class)
class StaffComplaintSecurityTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private StaffComplaintService service;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    private StaffComplaint complaint() {

        StaffComplaint complaint = new StaffComplaint();

        complaint.id = 10L;
        complaint.staffUserId = 2L;
        complaint.complainantUserId = 3L;
        complaint.category = "Service";
        complaint.description = "Test complaint";

        return complaint;
    }

    @Test
    @WithMockUser(username = "owner@test.com", roles = "OWNER")
    void ownerCanCreateComplaint() throws Exception {

        when(service.create(any(), eq("owner@test.com")))
                .thenReturn(
                        StaffComplaintResponse.from(complaint())
                );

        mvc.perform(
                        post("/api/owner/complaints")
                                .contentType("application/json")
                                .content("""
                                {
                                    "staffUserId": 2,
                                    "complainantUserId": 3,
                                    "category": "Service",
                                    "description": "Test complaint"
                                }
                                """)
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"));
    }

    @Test
    @WithMockUser(username = "owner@test.com", roles = "OWNER")
    void ownerCanViewComplaints() throws Exception {

        when(service.getComplaints("owner@test.com", null))
                .thenReturn(List.of());

        mvc.perform(get("/api/owner/complaints"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "owner@test.com", roles = "OWNER")
    void ownerCanResolveComplaint() throws Exception {

        StaffComplaint complaint = complaint();

        complaint.status = StaffComplaint.Status.RESOLVED;

        when(service.review(
                eq(10L),
                any(),
                eq("owner@test.com")
        )).thenReturn(
                StaffComplaintResponse.from(complaint)
        );

        mvc.perform(
                        patch("/api/owner/complaints/10/status")
                                .contentType("application/json")
                                .content("""
                                {
                                    "status": "RESOLVED",
                                    "reviewNotes": "Issue resolved"
                                }
                                """)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"));
    }

    @Test
    @WithMockUser(roles = "MANAGER")
    void managerCannotViewComplaints() throws Exception {

        mvc.perform(get("/api/owner/complaints"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }

    @Test
    @WithMockUser(roles = "COLLECTOR")
    void collectorCannotCreateComplaint() throws Exception {

        mvc.perform(
                        post("/api/owner/complaints")
                                .contentType("application/json")
                                .content("{}")
                )
                .andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }

    @Test
    @WithMockUser(roles = "BORROWER")
    void borrowerCannotResolveComplaint() throws Exception {

        mvc.perform(
                        patch("/api/owner/complaints/10/status")
                                .contentType("application/json")
                                .content("""
                                {
                                    "status": "RESOLVED",
                                    "reviewNotes": "Unauthorized review"
                                }
                                """)
                )
                .andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }
}