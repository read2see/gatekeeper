package com.ga.gatekeeper.service;

import com.ga.gatekeeper.model.Role;
import com.ga.gatekeeper.model.ScopeType;
import org.springframework.stereotype.Service;

@Service
public class RoleAssignmentValidator {

    public void validatePlatformRole(Role role) {
        if (role == null || role.getScopeType() != ScopeType.PLATFORM) {
            throw new IllegalArgumentException("Role must be a platform role");
        }
    }

    public void validateOrganizationRole(Role role) {
        if (role == null || role.getScopeType() != ScopeType.ORGANIZATION) {
            throw new IllegalArgumentException("Role must be an organization role");
        }
    }
}
