package com.quickcash.security;

import com.quickcash.config.SecurityConfig;

import com.quickcash.controller.BorrowerLoanController;
import com.quickcash.controller.ManagerBorrowerController;
import com.quickcash.controller.ManagerLoanController;

import com.quickcash.dto.LoanApplicationRequest;
import com.quickcash.dto.LoanApprovalRequest;
import com.quickcash.dto.LoanRejectionRequest;

import com.quickcash.service.BorrowerService;
import com.quickcash.service.LoanService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;

import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(
        controllers = {
                ManagerBorrowerController.class,
                ManagerLoanController.class,
                BorrowerLoanController.class
        },
        properties = {
                "jwt.secret=quickcash-kan54-api-security-test-secret-2026",
                "jwt.expiration=60000"
        }
)
@Import({
        SecurityConfig.class,
        JwtService.class
})
class BorrowerLoanApprovalApiSecurityTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private BorrowerService borrowerService;

    @MockitoBean
    private LoanService loanService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    private static final String SECRET =
            "quickcash-kan54-api-security-test-secret-2026";

    private static final String APPROVAL_JSON = """
            {
                "approvedAmount": 8000,
                "interestRate": 5,
                "repaymentPlanType": "MONTHLY_PRINCIPAL_ONLY"
            }
            """;

    private static final String REJECTION_JSON = """
            {
                "reason": "Insufficient documents"
            }
            """;

    private static final String APPLICATION_JSON = """
            {
                "requestedAmount": 10000,
                "purpose": "Business",
                "repaymentMonths": 3,
                "guarantorFullName": "Test Guarantor",
                "guarantorNic": "199012345678",
                "guarantorPhone": "0771234567",
                "guarantorAddress": "Test Address",
                "guarantorOccupation": "Employee"
            }
            """;

    // ============================================
    // JWT TOKEN HELPERS
    // ============================================

    private UserDetails createUser(
            String role,
            boolean enabled
    ) {

        return User.withUsername(emailFor(role))
                .password("test-only")
                .roles(role)
                .disabled(!enabled)
                .build();
    }

    private String emailFor(String role) {

        return role.toLowerCase() + "@example.test";
    }

    private String authorization(String role) {

        UserDetails user = createUser(role, true);

        when(
                userDetailsService.loadUserByUsername(
                        user.getUsername()
                )
        ).thenReturn(user);

        return "Bearer " + jwtService.generateToken(user);
    }

    // ============================================
    // MANAGER AND OWNER ACCESS
    // ============================================

    @ParameterizedTest
    @ValueSource(strings = {"MANAGER", "OWNER"})
    void authorizedRolesCanReviewBorrowersAndLoans(
            String role
    ) throws Exception {

        String auth = authorization(role);

        when(borrowerService.getPendingBorrowers())
                .thenReturn(List.of());

        when(loanService.getPendingLoans())
                .thenReturn(List.of());

        mvc.perform(
                get("/api/manager/borrowers/pending")
                        .header("Authorization", auth)
        ).andExpect(status().isOk());

        mvc.perform(
                put("/api/manager/borrowers/10/approve")
                        .header("Authorization", auth)
        ).andExpect(status().isOk());

        mvc.perform(
                put("/api/manager/borrowers/11/reject")
                        .header("Authorization", auth)
        ).andExpect(status().isOk());

        mvc.perform(
                get("/api/manager/loans/pending")
                        .header("Authorization", auth)
        ).andExpect(status().isOk());

        mvc.perform(
                put("/api/manager/loans/20/approve")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(APPROVAL_JSON)
        ).andExpect(status().isOk());

        mvc.perform(
                put("/api/manager/loans/21/reject")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(REJECTION_JSON)
        ).andExpect(status().isOk());

        verify(borrowerService).getPendingBorrowers();

        verify(borrowerService).approveBorrower(10L);
        verify(borrowerService).rejectBorrower(11L);

        verify(loanService).getPendingLoans();

        verify(loanService).approveLoan(
                eq(20L),
                eq(emailFor(role)),
                any(LoanApprovalRequest.class)
        );

        verify(loanService).rejectLoan(
                eq(21L),
                eq(emailFor(role)),
                any(LoanRejectionRequest.class)
        );
    }

    // ============================================
    // UNAUTHORIZED ROLE ACCESS
    // ============================================

    @ParameterizedTest
    @ValueSource(strings = {"BORROWER", "COLLECTOR"})
    void unauthorizedRolesCannotReviewBorrowersOrLoans(
            String role
    ) throws Exception {

        String auth = authorization(role);

        mvc.perform(
                get("/api/manager/borrowers/pending")
                        .header("Authorization", auth)
        ).andExpect(status().isForbidden());

        mvc.perform(
                put("/api/manager/borrowers/10/approve")
                        .header("Authorization", auth)
        ).andExpect(status().isForbidden());

        mvc.perform(
                put("/api/manager/borrowers/10/reject")
                        .header("Authorization", auth)
        ).andExpect(status().isForbidden());

        mvc.perform(
                get("/api/manager/loans/pending")
                        .header("Authorization", auth)
        ).andExpect(status().isForbidden());

        mvc.perform(
                put("/api/manager/loans/20/approve")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(APPROVAL_JSON)
        ).andExpect(status().isForbidden());

        mvc.perform(
                put("/api/manager/loans/20/reject")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(REJECTION_JSON)
        ).andExpect(status().isForbidden());

        verifyNoInteractions(
                borrowerService,
                loanService
        );
    }

    // ============================================
    // JWT AUTHENTICATION TESTS
    // ============================================

    @Test
    void missingTokenIsRejected() throws Exception {

        mvc.perform(
                put("/api/manager/borrowers/10/approve")
        ).andExpect(status().isForbidden());

        verifyNoInteractions(
                borrowerService,
                loanService
        );
    }

    @Test
    void malformedTokenIsRejected() throws Exception {

        mvc.perform(
                put("/api/manager/loans/20/approve")
                        .header(
                                "Authorization",
                                "Bearer invalid-test-token"
                        )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(APPROVAL_JSON)
        ).andExpect(status().isForbidden());

        verifyNoInteractions(
                borrowerService,
                loanService
        );
    }

    @Test
    void expiredTokenIsRejected() throws Exception {

        JwtService expiredTokenService =
                new JwtService();

        ReflectionTestUtils.setField(
                expiredTokenService,
                "jwtSecret",
                SECRET
        );

        ReflectionTestUtils.setField(
                expiredTokenService,
                "jwtExpiration",
                -60000L
        );

        UserDetails manager =
                createUser("MANAGER", true);

        String token = expiredTokenService
                .generateToken(manager);

        mvc.perform(
                put("/api/manager/borrowers/10/approve")
                        .header(
                                "Authorization",
                                "Bearer " + token
                        )
        ).andExpect(status().isForbidden());

        verifyNoInteractions(
                borrowerService,
                loanService
        );
    }

    @Test
    void disabledUserTokenIsRejected() throws Exception {

        UserDetails manager =
                createUser("MANAGER", true);

        String token = jwtService.generateToken(manager);

        UserDetails disabledManager =
                createUser("MANAGER", false);

        when(
                userDetailsService.loadUserByUsername(
                        manager.getUsername()
                )
        ).thenReturn(disabledManager);

        mvc.perform(
                put("/api/manager/borrowers/10/approve")
                        .header(
                                "Authorization",
                                "Bearer " + token
                        )
        ).andExpect(status().isForbidden());

        verifyNoInteractions(
                borrowerService,
                loanService
        );
    }

    // ============================================
    // BORROWER LOAN APPLICATION ACCESS
    // ============================================

    @ParameterizedTest
    @ValueSource(
            strings = {"OWNER", "MANAGER", "COLLECTOR"}
    )
    void otherRolesCannotApplyForBorrowerLoan(
            String role
    ) throws Exception {

        String auth = authorization(role);

        mvc.perform(
                post("/api/borrower/loans")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(APPLICATION_JSON)
        ).andExpect(status().isForbidden());

        mvc.perform(
                get("/api/borrower/loans")
                        .header("Authorization", auth)
        ).andExpect(status().isForbidden());

        verifyNoInteractions(loanService);
    }

    @Test
    void borrowerCanApplyAndReadOwnLoans()
            throws Exception {

        String auth = authorization("BORROWER");

        when(
                loanService.getMyLoans(
                        emailFor("BORROWER")
                )
        ).thenReturn(List.of());

        mvc.perform(
                post("/api/borrower/loans")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(APPLICATION_JSON)
        ).andExpect(status().isCreated());

        mvc.perform(
                get("/api/borrower/loans")
                        .header("Authorization", auth)
        ).andExpect(status().isOk());

        verify(loanService).applyForLoan(
                eq(emailFor("BORROWER")),
                any(LoanApplicationRequest.class)
        );

        verify(loanService).getMyLoans(
                emailFor("BORROWER")
        );
    }

    // ============================================
    // INVALID REQUEST VALIDATION
    // ============================================

    @Test
    void negativeApprovedAmountReturnsBadRequest()
            throws Exception {

        mvc.perform(
                put("/api/manager/loans/20/approve")
                        .header(
                                "Authorization",
                                authorization("MANAGER")
                        )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "approvedAmount": -1000,
                                    "interestRate": 5
                                }
                                """)
        ).andExpect(status().isBadRequest());

        verifyNoInteractions(loanService);
    }

    @Test
    void blankRejectionReasonReturnsBadRequest()
            throws Exception {

        mvc.perform(
                put("/api/manager/loans/20/reject")
                        .header(
                                "Authorization",
                                authorization("MANAGER")
                        )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "reason": ""
                                }
                                """)
        ).andExpect(status().isBadRequest());

        verifyNoInteractions(loanService);
    }

    @Test
    void invalidLoanApplicationReturnsBadRequest()
            throws Exception {

        mvc.perform(
                post("/api/borrower/loans")
                        .header(
                                "Authorization",
                                authorization("BORROWER")
                        )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "requestedAmount": -1000,
                                    "purpose": "",
                                    "repaymentMonths": 0
                                }
                                """)
        ).andExpect(status().isBadRequest());

        verifyNoInteractions(loanService);
    }

    // ============================================
    // API ERROR RESPONSES
    // ============================================

    @ParameterizedTest
    @ValueSource(ints = {404, 409})
    void borrowerReviewReturnsCorrectErrorStatus(
            int code
    ) throws Exception {

        when(borrowerService.approveBorrower(10L))
                .thenThrow(
                        new ResponseStatusException(
                                HttpStatus.valueOf(code),
                                "Test borrower review error"
                        )
                );

        mvc.perform(
                put("/api/manager/borrowers/10/approve")
                        .header(
                                "Authorization",
                                authorization("MANAGER")
                        )
        ).andExpect(status().is(code));
    }

    @ParameterizedTest
    @ValueSource(ints = {400, 404, 409})
    void loanReviewReturnsCorrectErrorStatus(
            int code
    ) throws Exception {

        when(
                loanService.approveLoan(
                        eq(20L),
                        eq(emailFor("MANAGER")),
                        any(LoanApprovalRequest.class)
                )
        ).thenThrow(
                new ResponseStatusException(
                        HttpStatus.valueOf(code),
                        "Test loan review error"
                )
        );

        mvc.perform(
                put("/api/manager/loans/20/approve")
                        .header(
                                "Authorization",
                                authorization("MANAGER")
                        )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(APPROVAL_JSON)
        ).andExpect(status().is(code));
    }
}