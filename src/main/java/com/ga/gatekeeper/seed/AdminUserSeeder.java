package com.ga.gatekeeper.seed;

import com.ga.gatekeeper.model.Role;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.model.UserPlatformRole;
import com.ga.gatekeeper.repository.RoleRepository;
import com.ga.gatekeeper.repository.UserPlatformRoleRepository;
import com.ga.gatekeeper.repository.UserRepository;
import com.ga.gatekeeper.service.RoleAssignmentValidator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class AdminUserSeeder implements Seeder {

    private static final Logger log = LoggerFactory.getLogger(AdminUserSeeder.class);

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserPlatformRoleRepository userPlatformRoleRepository;
    private final RoleAssignmentValidator roleAssignmentValidator;
    private final PasswordEncoder passwordEncoder;
    private final String adminEmail;
    private final String adminPassword;
    private final String activeProfiles;

    public AdminUserSeeder(
            UserRepository userRepository,
            RoleRepository roleRepository,
            UserPlatformRoleRepository userPlatformRoleRepository,
            RoleAssignmentValidator roleAssignmentValidator,
            PasswordEncoder passwordEncoder,
            @Value("${seed.admin.email}") String adminEmail,
            @Value("${seed.admin.password}") String adminPassword,
            @Value("${spring.profiles.active:}") String activeProfiles
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.userPlatformRoleRepository = userPlatformRoleRepository;
        this.roleAssignmentValidator = roleAssignmentValidator;
        this.passwordEncoder = passwordEncoder;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
        this.activeProfiles = activeProfiles;
    }

    @Override
    public void seed() {
        if (!activeProfiles.contains("dev")) {
            log.info("AdminUserSeeder: skipped, not dev profile");
            return;
        }

        log.info("AdminUserSeeder: starting");

        Role platformAdmin = roleRepository.findByCode(PlatformRoleSeeder.PLATFORM_ADMIN_CODE)
                .orElseThrow(() -> new IllegalStateException(
                        "Missing platform role: " + PlatformRoleSeeder.PLATFORM_ADMIN_CODE
                ));
        roleAssignmentValidator.validatePlatformRole(platformAdmin);

        User admin = userRepository.findByEmail(adminEmail)
                .orElseGet(this::createAdminUser);

        if (hasPlatformAdminAssignment(admin, platformAdmin)) {
            log.info("AdminUserSeeder: skipped, already seeded");
            return;
        }

        UserPlatformRole assignment = new UserPlatformRole();
        assignment.setUser(admin);
        assignment.setRole(platformAdmin);
        userPlatformRoleRepository.save(assignment);
        log.info("AdminUserSeeder: finished");
    }

    private User createAdminUser() {
        User admin = new User();
        admin.setEmail(adminEmail);
        admin.setPassword(passwordEncoder.encode(adminPassword));
        admin.setFullName("Platform Administrator");
        admin.setEmailVerified(true);
        admin.setActive(true);
        return userRepository.save(admin);
    }

    private boolean hasPlatformAdminAssignment(User admin, Role platformAdmin) {
        return userPlatformRoleRepository.findByUserId(admin.getId()).stream()
                .anyMatch(assignment -> platformAdmin.getId().equals(assignment.getRole().getId()));
    }
}
