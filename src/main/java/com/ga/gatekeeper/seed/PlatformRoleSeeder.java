package com.ga.gatekeeper.seed;

import com.ga.gatekeeper.model.Role;
import com.ga.gatekeeper.model.ScopeType;
import com.ga.gatekeeper.repository.RoleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class PlatformRoleSeeder implements Seeder {

    private static final Logger log = LoggerFactory.getLogger(PlatformRoleSeeder.class);

    public static final String PLATFORM_ADMIN_CODE = "PLATFORM_ADMIN";
    public static final String PLATFORM_STAFF_CODE = "PLATFORM_STAFF";

    private final RoleRepository roleRepository;

    public PlatformRoleSeeder(RoleRepository roleRepository) {
        this.roleRepository = roleRepository;
    }

    @Override
    public void seed() {
        log.info("PlatformRoleSeeder: starting");

        boolean adminSeeded = seedRole(PLATFORM_ADMIN_CODE, "Platform Admin");
        boolean staffSeeded = seedRole(PLATFORM_STAFF_CODE, "Platform Staff");

        if (!adminSeeded && !staffSeeded) {
            log.info("PlatformRoleSeeder: skipped, already seeded");
        } else {
            log.info("PlatformRoleSeeder: finished");
        }
    }

    private boolean seedRole(String code, String name) {
        if (roleRepository.findByCode(code).isPresent()) {
            return false;
        }

        Role role = new Role();
        role.setName(name);
        role.setCode(code);
        role.setScopeType(ScopeType.PLATFORM);
        role.setSystemRole(true);
        roleRepository.save(role);
        return true;
    }
}
