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
@Order(2)
public class OrganizationRoleSeeder implements CommandLineRunner {

    public static final String ORG_OWNER_CODE = "ORG_OWNER";
    public static final String ORG_DEVELOPER_CODE = "ORG_DEVELOPER";
    public static final String ORG_VIEWER_CODE = "ORG_VIEWER";

    private final RoleRepository roleRepository;

    public OrganizationRoleSeeder(RoleRepository roleRepository) {
        this.roleRepository = roleRepository;
    }

    @Override
    public void run(String... args) {
        seedRole(ORG_OWNER_CODE, "Organization Owner");
        seedRole(ORG_DEVELOPER_CODE, "Organization Developer");
        seedRole(ORG_VIEWER_CODE, "Organization Viewer");
    }

    private void seedRole(String code, String name) {
        if (roleRepository.findByCode(code).isPresent()) {
            return;
        }

        Role role = new Role();
        role.setName(name);
        role.setCode(code);
        role.setScopeType(ScopeType.ORGANIZATION);
        role.setSystemRole(true);
        roleRepository.save(role);
    }
}
