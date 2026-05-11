package com.ga.gatekeeper.seed;

import com.ga.gatekeeper.model.Role;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.model.UserPlatformRole;
import com.ga.gatekeeper.repository.RoleRepository;
import com.ga.gatekeeper.repository.UserPlatformRoleRepository;
import com.ga.gatekeeper.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@Profile("dev")
@Order(2)
public class AdminUserSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserPlatformRoleRepository userPlatformRoleRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminEmail;
    private final String adminPassword;

    public AdminUserSeeder(
            UserRepository userRepository,
            RoleRepository roleRepository,
            UserPlatformRoleRepository userPlatformRoleRepository,
            PasswordEncoder passwordEncoder,
            @Value("${seed.admin.email}") String adminEmail,
            @Value("${seed.admin.password}") String adminPassword
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.userPlatformRoleRepository = userPlatformRoleRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
    }

    @Override
    public void run(String... args) {
        Role platformAdmin = roleRepository.findByCode(PlatformRoleSeeder.PLATFORM_ADMIN_CODE)
                .orElseThrow(() -> new IllegalStateException(
                        "Missing platform role: " + PlatformRoleSeeder.PLATFORM_ADMIN_CODE
                ));

        User admin = userRepository.findByEmail(adminEmail)
                .orElseGet(this::createAdminUser);

        if (hasPlatformAdminAssignment(admin, platformAdmin)) {
            return;
        }

        UserPlatformRole assignment = new UserPlatformRole();
        assignment.setUser(admin);
        assignment.setRole(platformAdmin);
        userPlatformRoleRepository.save(assignment);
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
