package com.nurulaqilahahmad.expense_reimbursement.service;

import com.nurulaqilahahmad.expense_reimbursement.entity.AppUser;
import com.nurulaqilahahmad.expense_reimbursement.entity.EnumUserRole;
import com.nurulaqilahahmad.expense_reimbursement.repository.AppUserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
public class AppUserService {

    // app_user stores a single role, so a user with several gets the first match in this order
    private static final List<EnumUserRole> ROLE_PRIORITY = List.of(
            EnumUserRole.ADMIN, EnumUserRole.FINANCE, EnumUserRole.MANAGER, EnumUserRole.EMPLOYEE
    );

    private final AppUserRepository appUserRepository;

    public AppUserService(AppUserRepository appUserRepository) {
        this.appUserRepository = appUserRepository;
    }

    public AppUser getByIdentityProviderId(String identityProviderId) {
        return appUserRepository
                .findByIdentityProviderId(identityProviderId)
                .orElseThrow(() -> new RuntimeException("App user not found for identity provider ID: " + identityProviderId));
    }

    /**
     * Creates the app user from the Keycloak token on their first request. A user who can't be created is only
     * logged, so that endpoints which don't need an app user keep working for them.
     */
    public void createIfMissing(Jwt jwt, Collection<? extends GrantedAuthority> authorities) {
        String identityProviderId = jwt.getSubject();

        if (!StringUtils.hasText(identityProviderId)
                || appUserRepository.findByIdentityProviderId(identityProviderId).isPresent()) {
            return;
        }

        Optional<EnumUserRole> role = ROLE_PRIORITY.stream()
                .filter(candidate -> authorities.stream()
                        .anyMatch(authority -> ("ROLE_" + candidate.name()).equals(authority.getAuthority())))
                .findFirst();

        List<String> missing = List.of("preferred_username", "email", "given_name", "family_name").stream()
                .filter(claim -> !StringUtils.hasText(jwt.getClaimAsString(claim)))
                .toList();

        if (role.isEmpty() || !missing.isEmpty()) {
            log.warn("App user not created for identity provider ID {}: has app role = {}, missing token claims = {}",
                    identityProviderId, role.isPresent(), missing);
            return;
        }

        AppUser user = new AppUser();
        user.setIdentityProviderId(identityProviderId);
        user.setUsername(jwt.getClaimAsString("preferred_username"));
        user.setEmail(jwt.getClaimAsString("email"));
        user.setFirstName(jwt.getClaimAsString("given_name"));
        user.setLastName(jwt.getClaimAsString("family_name"));
        user.setRole(role.get());

        try {
            appUserRepository.saveAndFlush(user);
            log.info("Created app user for identity provider ID {}", identityProviderId);
        } catch (DataIntegrityViolationException ex) {
            // Expected when a parallel request created the same user first. Otherwise the username or email belongs
            // to another account, which must not be linked automatically.
            if (appUserRepository.findByIdentityProviderId(identityProviderId).isEmpty()) {
                log.error("App user not created for identity provider ID {}: username or email may already be in use",
                        identityProviderId, ex);
            }
        }
    }
}
