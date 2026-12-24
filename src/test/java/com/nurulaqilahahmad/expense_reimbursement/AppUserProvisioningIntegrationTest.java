package com.nurulaqilahahmad.expense_reimbursement;

import com.nurulaqilahahmad.expense_reimbursement.entity.AppUser;
import com.nurulaqilahahmad.expense_reimbursement.entity.EnumUserRole;
import com.nurulaqilahahmad.expense_reimbursement.repository.AppUserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Checks that app users are created from their Keycloak token, against a real database. */
@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
class AppUserProvisioningIntegrationTest {

    private static final String OWN_CLAIMS = "/api/claims/claims-by-employee";

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AppUserRepository appUserRepository;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    private final String subject = UUID.randomUUID().toString();

    @Test
    void firstRequest_createsUserFromToken_andLaterRequestsReuseIt() throws Exception {
        mockMvc.perform(get(OWN_CLAIMS).with(token(subject, subject, "EMPLOYEE"))).andExpect(status().isOk());

        AppUser created = appUserRepository.findByIdentityProviderId(subject).orElseThrow();
        assertEquals(subject, created.getUsername());
        assertEquals(subject + "@example.com", created.getEmail());
        assertEquals("Test", created.getFirstName());
        assertEquals("User", created.getLastName());
        assertEquals(EnumUserRole.EMPLOYEE, created.getRole());

        mockMvc.perform(get(OWN_CLAIMS).with(token(subject, subject, "EMPLOYEE"))).andExpect(status().isOk());
        assertEquals(created.getId(), appUserRepository.findByIdentityProviderId(subject).orElseThrow().getId());
    }

    @Test
    void userWithSeveralRoles_getsTheHighestOne() throws Exception {
        mockMvc.perform(get(OWN_CLAIMS).with(token(subject, subject, "EMPLOYEE", "MANAGER"))).andExpect(status().isOk());

        assertEquals(EnumUserRole.MANAGER, appUserRepository.findByIdentityProviderId(subject).orElseThrow().getRole());
    }

    @Test
    void parallelFirstRequests_allSucceed() throws Exception {
        int requests = 6;
        CyclicBarrier start = new CyclicBarrier(requests);
        ExecutorService executor = Executors.newFixedThreadPool(requests);

        try {
            List<Future<Integer>> statuses = new ArrayList<>();
            for (int i = 0; i < requests; i++) {
                statuses.add(executor.submit(() -> {
                    start.await();
                    return mockMvc.perform(get(OWN_CLAIMS).with(token(subject, subject, "EMPLOYEE")))
                            .andReturn().getResponse().getStatus();
                }));
            }
            for (Future<Integer> status : statuses) {
                assertEquals(200, status.get());
            }
        } finally {
            executor.shutdownNow();
        }

        assertTrue(appUserRepository.findByIdentityProviderId(subject).isPresent());
    }

    @Test
    void managerWithIncompleteProfile_isNotCreated_butCanStillWork() throws Exception {
        mockMvc.perform(get("/api/claims/pending").with(jwt()
                        .jwt(token -> token.subject(subject).claim("preferred_username", subject))
                        .authorities(new SimpleGrantedAuthority("ROLE_MANAGER"))))
                .andExpect(status().isOk());

        assertTrue(appUserRepository.findByIdentityProviderId(subject).isEmpty());
    }

    @Test
    void userWithoutAppRole_isNotCreated() throws Exception {
        mockMvc.perform(get(OWN_CLAIMS).with(token(subject, subject))).andExpect(status().isForbidden());

        assertTrue(appUserRepository.findByIdentityProviderId(subject).isEmpty());
    }

    @Test
    void accountWithAnotherUsersEmail_isNotLinkedToThatUser() throws Exception {
        mockMvc.perform(get(OWN_CLAIMS).with(token(subject, subject, "EMPLOYEE"))).andExpect(status().isOk());

        String other = UUID.randomUUID().toString();
        mockMvc.perform(get("/api/claims/pending").with(token(other, subject, "MANAGER"))).andExpect(status().isOk());

        assertTrue(appUserRepository.findByIdentityProviderId(other).isEmpty());
        assertTrue(appUserRepository.findByIdentityProviderId(subject).isPresent());
    }

    private static RequestPostProcessor token(String subject, String username, String... roles) {
        List<GrantedAuthority> authorities = Arrays.stream(roles)
                .<GrantedAuthority>map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                .toList();

        return jwt().jwt(token -> token
                .subject(subject)
                .claim("preferred_username", username)
                .claim("email", username + "@example.com")
                .claim("given_name", "Test")
                .claim("family_name", "User")
        ).authorities(authorities);
    }
}
