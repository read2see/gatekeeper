package com.ga.gatekeeper.repository;

import com.ga.gatekeeper.model.Role;
import com.ga.gatekeeper.model.ScopeType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RoleRepository extends JpaRepository<Role, UUID> {
    Optional<Role> findByCode(String code);

    List<Role> findByScopeTypeOrderByCodeAsc(ScopeType scopeType);
}
