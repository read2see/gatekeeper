package com.ga.gatekeeper.seed;

import com.ga.gatekeeper.model.Role;
import com.ga.gatekeeper.model.ScopeType;
import com.ga.gatekeeper.repository.RoleRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Profile("dev")
@Order(1)
public class PlatformRoleSeeder implements CommandLineRunner {
    public static final String PLATFORM_ADMIN_CODE = "PLATFORM_ADMIN";
    private final RoleRepository roleRepository;

    public PlatformRoleSeeder(RoleRepository roleRepository) {
        this.roleRepository = roleRepository;
    }

    @Override
    public void run(String... args) throws Exception {
        if(roleRepository.findByCode(PLATFORM_ADMIN_CODE).isPresent()) {
            return;
        }

        Role platformAdmin = new Role();
        platformAdmin.setName("Platform Admin");
        platformAdmin.setCode(PLATFORM_ADMIN_CODE);
        platformAdmin.setScopeType(ScopeType.PLATFORM);
        platformAdmin.setSystemRole(true);
        roleRepository.save(platformAdmin);
    }
}
