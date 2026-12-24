package com.nurulaqilahahmad.expense_reimbursement.controller;

import com.nurulaqilahahmad.expense_reimbursement.config.SecurityConfig;
import com.nurulaqilahahmad.expense_reimbursement.dto.response.ExpenseClaimResponse;
import com.nurulaqilahahmad.expense_reimbursement.service.AppUserService;
import com.nurulaqilahahmad.expense_reimbursement.service.ExpenseClaimService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ExpenseClaimController.class)
@Import(SecurityConfig.class)
class ExpenseClaimControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ExpenseClaimService expenseClaimService;

    @MockitoBean
    private AppUserService appUserService;

    @Test
    void submitClaim_whenEmployee_shouldReturnOk() throws Exception {
        UUID claimId = UUID.randomUUID();

        ExpenseClaimResponse response = new ExpenseClaimResponse();

        when(expenseClaimService.submitClaim(any(UUID.class), anyString())).thenReturn(response);

        mockMvc.perform(
                        post("/api/claims/{id}/submit", claimId)
                                .with(jwt()
                                        .jwt(jwt -> jwt
                                                .subject("employee-keycloak-id")
                                                .claim("preferred_username", "employee1")
                                        )
                                        .authorities(new SimpleGrantedAuthority("ROLE_EMPLOYEE"))
                                )
                )
                .andExpect(status().isOk());
    }

    @Test
    void approveClaim_whenEmployee_shouldReturnForbidden() throws Exception {
        UUID claimId = UUID.randomUUID();

        mockMvc.perform(
                        post("/api/claims/{id}/approve", claimId)
                                .with(jwt()
                                        .jwt(jwt -> jwt
                                                .subject("employee-keycloak-id")
                                                .claim("preferred_username","employee1")
                                        )
                                        .authorities(new SimpleGrantedAuthority("ROLE_EMPLOYEE"))
                                )
                )
                .andExpect(status().isForbidden());
    }

    @Test
    void approveClaim_whenManager_shouldReturnOk() throws Exception {
        UUID claimId = UUID.randomUUID();

        ExpenseClaimResponse response = new ExpenseClaimResponse();

        when(expenseClaimService.approveClaim(claimId)).thenReturn(response);

        mockMvc.perform(
                        post("/api/claims/{id}/approve", claimId)
                                .with(jwt()
                                        .jwt(jwt -> jwt
                                                .subject("manager-keycloak-id")
                                                .claim("preferred_username", "manager1")
                                        )
                                        .authorities(new SimpleGrantedAuthority("ROLE_MANAGER"))
                                )
                )
                .andExpect(status().isOk());
    }

    @Test
    void payClaim_whenFinance_shouldReturnOk() throws Exception {
        UUID claimId = UUID.randomUUID();

        ExpenseClaimResponse response = new ExpenseClaimResponse();

        when(expenseClaimService.markClaimAsPaid(claimId)).thenReturn(response);

        mockMvc.perform(
                        post("/api/claims/{id}/pay", claimId)
                                .with(jwt()
                                        .jwt(jwt -> jwt
                                                .subject("finance-keycloak-id")
                                                .claim("preferred_username", "finance1")
                                        )
                                        .authorities(new SimpleGrantedAuthority("ROLE_FINANCE"))
                                )
                )
                .andExpect(status().isOk());
    }

    @Test
    void submitClaim_withoutAuthentication_shouldReturnUnauthorized() throws Exception {
        UUID claimId = UUID.randomUUID();

        mockMvc.perform(
                        post("/api/claims/{id}/submit", claimId)
                )
                .andExpect(status().isUnauthorized());
    }

    @Test
    void reviseClaim_whenEmployee_shouldUseJwtSubject() throws Exception {
        UUID claimId = UUID.randomUUID();

        String identityProviderId = "employee-keycloak-id";

        ExpenseClaimResponse response = new ExpenseClaimResponse();

        when(expenseClaimService.reviseClaim(claimId, identityProviderId)).thenReturn(response);

        mockMvc.perform(
                        post("/api/claims/{id}/revise", claimId)
                                .with(jwt()
                                        .jwt(jwt -> jwt
                                                .subject(identityProviderId)
                                                .claim("preferred_username", "employee1")
                                        )
                                        .authorities(new SimpleGrantedAuthority("ROLE_EMPLOYEE"))
                                )
                )
                .andExpect(status().isOk());
    }

    @Test
    void readAnyClaim_whenEmployee_shouldReturnForbidden() throws Exception {
        var employee = jwt().authorities(new SimpleGrantedAuthority("ROLE_EMPLOYEE"));

        mockMvc.perform(get("/api/claims").with(employee)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/claims/{id}", UUID.randomUUID()).with(employee)).andExpect(status().isForbidden());
    }

    @Test
    void readAnyClaim_whenManagerOrFinance_shouldReturnOk() throws Exception {
        for (String role : new String[]{"ROLE_MANAGER", "ROLE_FINANCE"}) {
            var reviewer = jwt().authorities(new SimpleGrantedAuthority(role));

            mockMvc.perform(get("/api/claims").with(reviewer)).andExpect(status().isOk());
            mockMvc.perform(get("/api/claims/{id}", UUID.randomUUID()).with(reviewer)).andExpect(status().isOk());
        }
    }
}
