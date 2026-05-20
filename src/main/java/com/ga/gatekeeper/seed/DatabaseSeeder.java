package com.ga.gatekeeper.seed;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(1)
public class DatabaseSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DatabaseSeeder.class);

    private final PlatformRoleSeeder platformRoleSeeder;
    private final OrganizationRoleSeeder organizationRoleSeeder;
    private final PermissionSeeder permissionSeeder;
    private final RolePermissionSeeder rolePermissionSeeder;
    private final AdminUserSeeder adminUserSeeder;
    private final DemoSeeder demoSeeder;
    private final boolean runSeeders;

    public DatabaseSeeder(
            PlatformRoleSeeder platformRoleSeeder,
            OrganizationRoleSeeder organizationRoleSeeder,
            PermissionSeeder permissionSeeder,
            RolePermissionSeeder rolePermissionSeeder,
            AdminUserSeeder adminUserSeeder,
            DemoSeeder demoSeeder,
            @Value("${app.run-seeders:true}") boolean runSeeders
    ) {
        this.platformRoleSeeder = platformRoleSeeder;
        this.organizationRoleSeeder = organizationRoleSeeder;
        this.permissionSeeder = permissionSeeder;
        this.rolePermissionSeeder = rolePermissionSeeder;
        this.adminUserSeeder = adminUserSeeder;
        this.demoSeeder = demoSeeder;
        this.runSeeders = runSeeders;
    }

    @Override
    public void run(String... args) {
        if (!runSeeders) {
            log.info("DatabaseSeeder: skipped, app.run-seeders=false");
            return;
        }

        log.info("DatabaseSeeder: starting");
        platformRoleSeeder.seed();
        organizationRoleSeeder.seed();
        permissionSeeder.seed();
        rolePermissionSeeder.seed();
        adminUserSeeder.seed();
        demoSeeder.seed();
        log.info("DatabaseSeeder: finished");
    }
}
