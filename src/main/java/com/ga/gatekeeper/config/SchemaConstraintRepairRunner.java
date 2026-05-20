package com.ga.gatekeeper.config;

import com.ga.gatekeeper.model.OrganizationStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.stream.Collectors;

@Component
@Order(0)
public class SchemaConstraintRepairRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(SchemaConstraintRepairRunner.class);

    private final JdbcTemplate jdbcTemplate;

    public SchemaConstraintRepairRunner(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(String... args) {
        refreshOrganizationStatusConstraint();
    }

    private void refreshOrganizationStatusConstraint() {
        String allowedStatuses = Arrays.stream(OrganizationStatus.values())
                .map(status -> "'" + status.name() + "'")
                .collect(Collectors.joining(", "));

        jdbcTemplate.execute("ALTER TABLE organizations DROP CONSTRAINT IF EXISTS organizations_status_check");
        jdbcTemplate.execute("""
                ALTER TABLE organizations ADD CONSTRAINT organizations_status_check
                CHECK (status IN (%s))
                """.formatted(allowedStatuses));

        log.info("SchemaConstraintRepairRunner: refreshed organizations_status_check");
    }
}
