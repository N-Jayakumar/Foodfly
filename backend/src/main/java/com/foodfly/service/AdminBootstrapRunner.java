package com.foodfly.service;

import com.foodfly.config.FoodFlyConfig;
import com.foodfly.entity.RoleEntity;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.entity.UserProfileEntity;
import com.foodfly.entity.UserRoleEntity;
import com.foodfly.entity.UserStatus;
import com.foodfly.repository.RoleRepository;
import com.foodfly.repository.UserAccountRepository;
import com.foodfly.repository.UserProfileRepository;
import com.foodfly.repository.UserRoleRepository;
import com.foodfly.security.RoleConstants;
import io.quarkus.elytron.security.common.BcryptUtil;
import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import java.time.Instant;
import java.util.UUID;
import org.jboss.logging.Logger;

/**
 * Environment-driven bootstrapper for the initial Admin account.
 * Runs only when FOODFLY_BOOTSTRAP_ADMIN_EMAIL and FOODFLY_BOOTSTRAP_ADMIN_PASSWORD are provided.
 */
@ApplicationScoped
public class AdminBootstrapRunner {

    private static final Logger LOG = Logger.getLogger(AdminBootstrapRunner.class);

    @Inject
    FoodFlyConfig foodFlyConfig;

    @Inject
    UserAccountRepository userAccountRepository;

    @Inject
    RoleRepository roleRepository;

    @Inject
    UserRoleRepository userRoleRepository;

    @Inject
    UserProfileRepository userProfileRepository;

    @Transactional
    void onStart(@Observes StartupEvent event) {
        String email = foodFlyConfig.bootstrapAdmin().email().map(String::trim).orElse("");
        String password = foodFlyConfig.bootstrapAdmin().password().orElse("");

        if (email.isBlank() || password.isBlank()) {
            return;
        }

        if (userAccountRepository.existsByEmailIgnoreCase(email)) {
            return;
        }

        RoleEntity adminRole = roleRepository.findByCode(RoleConstants.ADMIN).orElse(null);
        if (adminRole == null) {
            LOG.warn("ADMIN role not seeded yet; skipping admin bootstrap.");
            return;
        }

        String phone = foodFlyConfig.bootstrapAdmin().phone()
            .map(String::trim)
            .filter(p -> !p.isBlank())
            .orElse("+919000000001");

        if (userAccountRepository.existsByPhone(phone)) {
            LOG.warnf("Bootstrap admin phone %s already in use; skipping bootstrap.", phone);
            return;
        }

        UserAccountEntity admin = new UserAccountEntity();
        admin.setUuid(UUID.randomUUID().toString());
        admin.setEmail(email.toLowerCase());
        admin.setPhone(phone);
        admin.setPasswordHash(BcryptUtil.bcryptHash(password, 12));
        admin.setStatus(UserStatus.ACTIVE);
        admin.setEmailVerified(true);
        admin.setPhoneVerified(true);
        admin.setPasswordChangedAt(Instant.now());
        userAccountRepository.persist(admin);

        UserProfileEntity profile = new UserProfileEntity();
        profile.setUser(admin);
        profile.setFullName(foodFlyConfig.bootstrapAdmin().fullName());
        profile.setPreferredLanguage("en");
        userProfileRepository.persist(profile);

        UserRoleEntity userRole = new UserRoleEntity();
        userRole.setUser(admin);
        userRole.setRole(adminRole);
        userRole.setAssignedAt(Instant.now());
        userRoleRepository.persist(userRole);

        LOG.infof("Bootstrapped initial ADMIN account for %s", admin.getEmail());
    }
}
