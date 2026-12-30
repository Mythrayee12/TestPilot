package com.testpilot.user.bootstrap;

import com.testpilot.config.BootstrapAdminProperties;
import com.testpilot.user.entity.Role;
import com.testpilot.user.entity.RoleName;
import com.testpilot.user.entity.User;
import com.testpilot.user.repository.RoleRepository;
import com.testpilot.user.repository.UserRepository;
import java.util.Locale;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Safely seeds the initial ADMIN account once when explicitly enabled via environment variables.
 * Self-registration never permits ADMIN escalation.
 */
@Component
public class BootstrapAdminInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BootstrapAdminInitializer.class);

    private final BootstrapAdminProperties properties;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    public BootstrapAdminInitializer(
            BootstrapAdminProperties properties,
            UserRepository userRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.properties = properties;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!properties.enabled()) {
            return;
        }
        if (userRepository.countByRoleName(RoleName.ADMIN) > 0) {
            log.info("Bootstrap admin skipped: an ADMIN account already exists");
            return;
        }
        if (isBlank(properties.email()) || isBlank(properties.username()) || isBlank(properties.password())) {
            throw new IllegalStateException(
                    "BOOTSTRAP_ADMIN_EMAIL, BOOTSTRAP_ADMIN_USERNAME, and BOOTSTRAP_ADMIN_PASSWORD "
                            + "must all be set when BOOTSTRAP_ADMIN_ENABLED=true"
            );
        }
        if (properties.password().length() < 12) {
            throw new IllegalStateException("BOOTSTRAP_ADMIN_PASSWORD must be at least 12 characters long");
        }

        String normalizedEmail = properties.email().trim().toLowerCase(Locale.ROOT);
        String normalizedUsername = properties.username().trim();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)
                || userRepository.existsByUsernameIgnoreCase(normalizedUsername)) {
            throw new IllegalStateException("Bootstrap admin email or username is already registered");
        }

        Role adminRole = roleRepository.findByName(RoleName.ADMIN)
                .orElseThrow(() -> new IllegalStateException("ADMIN role not found; check Flyway migrations"));
        User admin = new User(
                normalizedEmail,
                normalizedUsername,
                passwordEncoder.encode(properties.password()),
                isBlank(properties.fullName()) ? "System Administrator" : properties.fullName().trim()
        );
        admin.replaceRoles(Set.of(adminRole));
        userRepository.save(admin);
        log.info("Initial ADMIN account '{}' created via bootstrap configuration", normalizedUsername);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
