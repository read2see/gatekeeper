package com.ga.gatekeeper.seed;

import com.ga.gatekeeper.model.Role;
import com.ga.gatekeeper.model.ScopeType;
import com.ga.gatekeeper.repository.RoleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class OrganizationRoleSeeder implements Seeder {

    private static final Logger log = LoggerFactory.getLogger(OrganizationRoleSeeder.class);

    public static final String ORG_OWNER_CODE = "ORG_OWNER";
    public static final String ORG_DEVELOPER_CODE = "ORG_DEVELOPER";
    public static final String ORG_VIEWER_CODE = "ORG_VIEWER";

    private final RoleRepository roleRepository;

    public OrganizationRoleSeeder(RoleRepository roleRepository) {
        this.roleRepository = roleRepository;
    }

    @Override
    public void seed() {
        log.info("OrganizationRoleSeeder: starting");

        boolean ownerSeeded = seedRole(ORG_OWNER_CODE, "Organization Owner");
        boolean developerSeeded = seedRole(ORG_DEVELOPER_CODE, "Organization Developer");
        boolean viewerSeeded = seedRole(ORG_VIEWER_CODE, "Organization Viewer");

        if (!ownerSeeded && !developerSeeded && !viewerSeeded) {
            log.info("OrganizationRoleSeeder: skipped, already seeded");
        } else {
            log.info("OrganizationRoleSeeder: finished");
        }
    }

    private boolean seedRole(String code, String name) {
        if (roleRepository.findByCode(code).isPresent()) {
            return false;
        }

        Role role = new Role();
        role.setName(name);
        role.setCode(code);
        role.setScopeType(ScopeType.ORGANIZATION);
        role.setSystemRole(true);
        roleRepository.save(role);
        return true;
    }
}
