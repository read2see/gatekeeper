package com.ga.gatekeeper.service;

import com.ga.gatekeeper.dto.mapper.PageMetaFactory;
import com.ga.gatekeeper.dto.mapper.UserAdminMapper;
import com.ga.gatekeeper.dto.response.ListResponse;
import com.ga.gatekeeper.dto.response.admin.UserAdminDetailResponse;
import com.ga.gatekeeper.dto.response.admin.UserAdminResponse;
import com.ga.gatekeeper.exception.SelfSuspensionForbiddenException;
import com.ga.gatekeeper.exception.UserNotFoundException;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.model.UserPlatformRole;
import com.ga.gatekeeper.repository.UserPlatformRoleRepository;
import com.ga.gatekeeper.repository.UserRepository;
import com.ga.gatekeeper.specification.UserSpecification;
import com.ga.gatekeeper.util.PageableSortMapper;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class UserAdminService {

    private static final Map<String, String> SORT_PROPERTY_ALIASES = PageableSortMapper.withTimestampAliases(Map.ofEntries(
            Map.entry("full_name", "fullName"),
            Map.entry("email_verified", "emailVerified")
    ));

    private final UserRepository userRepository;
    private final UserPlatformRoleRepository userPlatformRoleRepository;
    private final UserAdminMapper userAdminMapper;

    public UserAdminService(
            UserRepository userRepository,
            UserPlatformRoleRepository userPlatformRoleRepository,
            UserAdminMapper userAdminMapper
    ) {
        this.userRepository = userRepository;
        this.userPlatformRoleRepository = userPlatformRoleRepository;
        this.userAdminMapper = userAdminMapper;
    }

    public ListResponse<UserAdminResponse> listAllForAdmin(
            Pageable pageable,
            UUID id,
            String email,
            String fullName,
            Boolean active,
            Boolean emailVerified,
            boolean includeDeleted,
            String search
    ) {
        Specification<User> spec = UserSpecification.withSearchCriteria(id, email, fullName, active, emailVerified)
                .and(UserSpecification.withGeneralSearch(search))
                .and(UserSpecification.includeDeleted(includeDeleted));

        Page<User> page = userRepository.findAll(spec, PageableSortMapper.map(pageable, SORT_PROPERTY_ALIASES));
        List<UserAdminResponse> items = page.getContent().stream()
                .map(userAdminMapper::toUserAdminResponse)
                .toList();

        return new ListResponse<>(items, PageMetaFactory.from(page));
    }

    public UserAdminDetailResponse getForAdmin(UUID userId) {
        User user = requireUser(userId);
        List<String> platformRoleCodes = userPlatformRoleRepository.findByUserId(userId).stream()
                .map(UserPlatformRole::getRole)
                .map(role -> role.getCode())
                .sorted()
                .toList();

        return userAdminMapper.toUserAdminDetailResponse(user, platformRoleCodes);
    }

    @Transactional
    public UserAdminResponse updateStatus(UUID userId, boolean active, UUID actorUserId) {
        if (!active) {
            assertNotSelf(userId, actorUserId);
        }

        User user = requireUser(userId);
        if (user.isActive() == active) {
            return userAdminMapper.toUserAdminResponse(user);
        }

        user.setActive(active);
        user = userRepository.save(user);
        return userAdminMapper.toUserAdminResponse(user);
    }

    @Transactional
    public UserAdminResponse suspend(UUID userId, UUID actorUserId) {
        return updateStatus(userId, false, actorUserId);
    }

    @Transactional
    public UserAdminResponse reactivate(UUID userId) {
        return updateStatus(userId, true, null);
    }

    @Transactional
    public UserAdminResponse softDelete(UUID userId, UUID actorUserId) {
        assertNotSelf(userId, actorUserId);

        User user = requireUser(userId);
        if (user.getDeletedAt() != null) {
            return userAdminMapper.toUserAdminResponse(user);
        }

        user.setDeletedAt(LocalDateTime.now());
        user.setActive(false);
        user = userRepository.save(user);
        return userAdminMapper.toUserAdminResponse(user);
    }

    private User requireUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(UserNotFoundException::new);
    }

    private static void assertNotSelf(UUID userId, UUID actorUserId) {
        if (userId.equals(actorUserId)) {
            throw new SelfSuspensionForbiddenException();
        }
    }
}
