package com.quickcash.security;

import com.quickcash.config.SecurityConfig;
import com.quickcash.controller.OwnerCollectorController;
import com.quickcash.service.OwnerCollectorService;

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

@WebMvcTest(OwnerCollectorController.class)
@Import(SecurityConfig.class)
class OwnerCollectorSecurityTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private OwnerCollectorService service;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    @WithMockUser(
            username = "owner@test.com",
            roles = "OWNER"
    )
    void ownerCanViewCollectors() throws Exception {

        when(service.getAllCollectors("owner@test.com"))
                .thenReturn(List.of());

        mvc.perform(get("/api/owner/collectors"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "MANAGER")
    void managerCannotViewCollectors() throws Exception {

        mvc.perform(get("/api/owner/collectors"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }

    @Test
    @WithMockUser(roles = "COLLECTOR")
    void collectorCannotCreateCollector() throws Exception {

        mvc.perform(post("/api/owner/collectors")
                        .contentType("application/json")
                        .content("{}"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }

    @Test
    @WithMockUser(roles = "BORROWER")
    void borrowerCannotViewCollectors() throws Exception {

        mvc.perform(get("/api/owner/collectors"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }

    @Test
    @WithMockUser(roles = "MANAGER")
    void managerCannotSuspendCollector() throws Exception {

        mvc.perform(
                        patch("/api/owner/collectors/2/status")
                                .contentType("application/json")
                                .content("""
                                        {
                                            "status": "SUSPENDED"
                                        }
                                        """))
                .andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }
}