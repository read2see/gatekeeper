package com.ga.gatekeeper.service;

import com.ga.gatekeeper.dto.mapper.MembershipMapper;
import com.ga.gatekeeper.exception.DuplicateMembershipException;
import com.ga.gatekeeper.exception.LastOrganizationOwnerException;
import com.ga.gatekeeper.exception.MembershipNotFoundException;
import com.ga.gatekeeper.exception.SelfMembershipRemovalForbiddenException;
import com.ga.gatekeeper.model.Membership;
import com.ga.gatekeeper.model.MembershipStatus;
import com.ga.gatekeeper.model.Organization;
import com.ga.gatekeeper.model.PermissionCodes;
import com.ga.gatekeeper.model.Role;
import com.ga.gatekeeper.model.ScopeType;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.repository.MembershipRepository;
import com.ga.gatekeeper.repository.OrganizationRepository;
import com.ga.gatekeeper.repository.RoleRepository;
import com.ga.gatekeeper.repository.UserRepository;
import com.ga.gatekeeper.seed.OrganizationRoleSeeder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MembershipServiceTest {

    @Mock
    private OrgAuthorizationService orgAuthorizationService;

    @Mock
    private OrganizationRepository organizationRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private RoleAssignmentValidator roleAssignmentValidator;

    @Mock
    private MembershipRepository membershipRepository;

    @Mock
    private MembershipMapper membershipMapper;

    private MembershipService membershipService;

    private UUID organizationId;
    private UUID membershipId;
    private UUID userId;
    private UUID actorId;
    private Organization organization;
    private User user;
    private User actor;
    private Role ownerRole;
    private Role developerRole;
    private Role viewerRole;
    private Membership membership;

    @BeforeEach
    void setUp() {
        membershipService = new MembershipService(
                orgAuthorizationService,
                organizationRepository,
                userRepository,
                roleRepository,
                roleAssignmentValidator,
                membershipRepository,
                membershipMapper
        );

        organizationId = UUID.randomUUID();
        membershipId = UUID.randomUUID();
        userId = UUID.randomUUID();
        actorId = UUID.randomUUID();

        organization = new Organization();
        organization.setId(organizationId);
        organization.setName("Acme Corp");
        organization.setSlug("acme");

        user = new User();
        user.setId(userId);
        user.setEmail("member@example.com");
        user.setFullName("Member User");

        actor = new User();
        actor.setId(actorId);
        actor.setEmail("owner@example.com");
        actor.setFullName("Owner User");

        ownerRole = organizationRole(OrganizationRoleSeeder.ORG_OWNER_CODE, "Organization Owner");
        developerRole = organizationRole(OrganizationRoleSeeder.ORG_DEVELOPER_CODE, "Organization Developer");
        viewerRole = organizationRole(OrganizationRoleSeeder.ORG_VIEWER_CODE, "Organization Viewer");

        membership = new Membership();
        membership.setId(membershipId);
        membership.setUser(user);
        membership.setOrganization(organization);
        membership.setRole(developerRole);
        membership.setStatus(MembershipStatus.ACTIVE);
        membership.setJoinedAt(LocalDateTime.now().minusDays(1));
    }

    @Test
    @DisplayName("Should add new member with ACTIVE status")
    void shouldAddNewMember() {
        when(organizationRepository.findById(organizationId)).thenReturn(Optional.of(organization));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(roleRepository.findByCode(OrganizationRoleSeeder.ORG_DEVELOPER_CODE))
                .thenReturn(Optional.of(developerRole));
        when(membershipRepository.findByUserIdAndOrganizationId(userId, organizationId))
                .thenReturn(Optional.empty());
        when(membershipRepository.save(any(Membership.class))).thenAnswer(invocation -> {
            Membership saved = invocation.getArgument(0);
            saved.setId(membershipId);
            return saved;
        });

        Membership created = membershipService.add(
                organizationId,
                userId,
                null,
                OrganizationRoleSeeder.ORG_DEVELOPER_CODE
        );

        ArgumentCaptor<Membership> captor = ArgumentCaptor.forClass(Membership.class);
        verify(membershipRepository).save(captor.capture());

        Membership saved = captor.getValue();
        assertThat(saved.getUser()).isSameAs(user);
        assertThat(saved.getOrganization()).isSameAs(organization);
        assertThat(saved.getRole()).isSameAs(developerRole);
        assertThat(saved.getStatus()).isEqualTo(MembershipStatus.ACTIVE);
        assertThat(created).isSameAs(saved);
        verify(orgAuthorizationService).requireOrgPermission(organizationId, PermissionCodes.ORG_MEMBERS_INVITE);
        verify(roleAssignmentValidator).validateOrganizationRole(developerRole);
    }

    @Test
    @DisplayName("Should reactivate previously removed membership")
    void shouldReactivateRemovedMembership() {
        LocalDateTime originalJoinedAt = membership.getJoinedAt();
        membership.setStatus(MembershipStatus.REMOVED);

        when(organizationRepository.findById(organizationId)).thenReturn(Optional.of(organization));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(roleRepository.findByCode(OrganizationRoleSeeder.ORG_VIEWER_CODE))
                .thenReturn(Optional.of(viewerRole));
        when(membershipRepository.findByUserIdAndOrganizationId(userId, organizationId))
                .thenReturn(Optional.of(membership));
        when(membershipRepository.save(membership)).thenAnswer(invocation -> invocation.getArgument(0));

        Membership reactivated = membershipService.add(
                organizationId,
                userId,
                null,
                OrganizationRoleSeeder.ORG_VIEWER_CODE
        );

        assertThat(reactivated.getStatus()).isEqualTo(MembershipStatus.ACTIVE);
        assertThat(reactivated.getRole()).isSameAs(viewerRole);
        assertThat(reactivated.getJoinedAt()).isEqualTo(originalJoinedAt);
        verify(orgAuthorizationService).requireOrgPermission(organizationId, PermissionCodes.ORG_MEMBERS_INVITE);
    }

    @Test
    @DisplayName("Should reject duplicate active membership on add")
    void shouldRejectDuplicateActiveMembership() {
        when(organizationRepository.findById(organizationId)).thenReturn(Optional.of(organization));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(roleRepository.findByCode(OrganizationRoleSeeder.ORG_DEVELOPER_CODE))
                .thenReturn(Optional.of(developerRole));
        when(membershipRepository.findByUserIdAndOrganizationId(userId, organizationId))
                .thenReturn(Optional.of(membership));

        assertThatThrownBy(() -> membershipService.add(
                organizationId,
                userId,
                null,
                OrganizationRoleSeeder.ORG_DEVELOPER_CODE
        ))
                .isInstanceOf(DuplicateMembershipException.class);

        verify(membershipRepository, never()).save(any(Membership.class));
    }

    @Test
    @DisplayName("Should reject duplicate suspended membership on add")
    void shouldRejectDuplicateSuspendedMembership() {
        membership.setStatus(MembershipStatus.SUSPENDED);

        when(organizationRepository.findById(organizationId)).thenReturn(Optional.of(organization));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(roleRepository.findByCode(OrganizationRoleSeeder.ORG_DEVELOPER_CODE))
                .thenReturn(Optional.of(developerRole));
        when(membershipRepository.findByUserIdAndOrganizationId(userId, organizationId))
                .thenReturn(Optional.of(membership));

        assertThatThrownBy(() -> membershipService.add(
                organizationId,
                userId,
                null,
                OrganizationRoleSeeder.ORG_DEVELOPER_CODE
        ))
                .isInstanceOf(DuplicateMembershipException.class);

        verify(membershipRepository, never()).save(any(Membership.class));
    }

    @Test
    @DisplayName("Should soft remove non-owner member")
    void shouldRemoveNonOwnerMember() {
        when(orgAuthorizationService.requireCurrentUser()).thenReturn(actor);
        when(membershipRepository.findByIdAndOrganizationId(membershipId, organizationId))
                .thenReturn(Optional.of(membership));
        when(membershipRepository.save(membership)).thenAnswer(invocation -> invocation.getArgument(0));

        Membership removed = membershipService.remove(organizationId, membershipId);

        assertThat(removed.getStatus()).isEqualTo(MembershipStatus.REMOVED);
        verify(orgAuthorizationService).requireOrgPermission(organizationId, PermissionCodes.ORG_MEMBERS_REMOVE);
        verify(membershipRepository, never()).countByOrganizationIdAndRole_CodeAndStatus(
                organizationId,
                OrganizationRoleSeeder.ORG_OWNER_CODE,
                MembershipStatus.ACTIVE
        );
    }

    @Test
    @DisplayName("Should reject self removal")
    void shouldRejectSelfRemoval() {
        membership.setUser(actor);

        when(orgAuthorizationService.requireCurrentUser()).thenReturn(actor);
        when(membershipRepository.findByIdAndOrganizationId(membershipId, organizationId))
                .thenReturn(Optional.of(membership));

        assertThatThrownBy(() -> membershipService.remove(organizationId, membershipId))
                .isInstanceOf(SelfMembershipRemovalForbiddenException.class);

        verify(membershipRepository, never()).save(any(Membership.class));
        verify(membershipRepository, never()).countByOrganizationIdAndRole_CodeAndStatus(
                any(),
                any(),
                any()
        );
    }

    @Test
    @DisplayName("Should reject removing last active organization owner")
    void shouldRejectRemovingLastOwner() {
        membership.setRole(ownerRole);

        when(orgAuthorizationService.requireCurrentUser()).thenReturn(actor);
        when(membershipRepository.findByIdAndOrganizationId(membershipId, organizationId))
                .thenReturn(Optional.of(membership));
        when(membershipRepository.countByOrganizationIdAndRole_CodeAndStatus(
                organizationId,
                OrganizationRoleSeeder.ORG_OWNER_CODE,
                MembershipStatus.ACTIVE
        )).thenReturn(1L);

        assertThatThrownBy(() -> membershipService.remove(organizationId, membershipId))
                .isInstanceOf(LastOrganizationOwnerException.class);

        verify(membershipRepository, never()).save(any(Membership.class));
    }

    @Test
    @DisplayName("Should allow removing owner when other active owners exist")
    void shouldAllowRemovingOwnerWhenOthersExist() {
        membership.setRole(ownerRole);

        when(orgAuthorizationService.requireCurrentUser()).thenReturn(actor);
        when(membershipRepository.findByIdAndOrganizationId(membershipId, organizationId))
                .thenReturn(Optional.of(membership));
        when(membershipRepository.countByOrganizationIdAndRole_CodeAndStatus(
                organizationId,
                OrganizationRoleSeeder.ORG_OWNER_CODE,
                MembershipStatus.ACTIVE
        )).thenReturn(2L);
        when(membershipRepository.save(membership)).thenAnswer(invocation -> invocation.getArgument(0));

        Membership removed = membershipService.remove(organizationId, membershipId);

        assertThat(removed.getStatus()).isEqualTo(MembershipStatus.REMOVED);
    }

    @Test
    @DisplayName("Should update membership role")
    void shouldUpdateMembershipRole() {
        when(membershipRepository.findByIdAndOrganizationId(membershipId, organizationId))
                .thenReturn(Optional.of(membership));
        when(roleRepository.findByCode(OrganizationRoleSeeder.ORG_VIEWER_CODE))
                .thenReturn(Optional.of(viewerRole));
        when(membershipRepository.save(membership)).thenAnswer(invocation -> invocation.getArgument(0));

        Membership updated = membershipService.updateRole(
                organizationId,
                membershipId,
                OrganizationRoleSeeder.ORG_VIEWER_CODE
        );

        assertThat(updated.getRole()).isSameAs(viewerRole);
        verify(orgAuthorizationService).requireOrgPermission(
                organizationId,
                PermissionCodes.ORG_MEMBERS_ROLES_ASSIGN
        );
        verify(roleAssignmentValidator).validateOrganizationRole(viewerRole);
    }

    @Test
    @DisplayName("Should return unchanged membership for no-op role update")
    void shouldReturnUnchangedMembershipForNoOpRoleUpdate() {
        when(membershipRepository.findByIdAndOrganizationId(membershipId, organizationId))
                .thenReturn(Optional.of(membership));
        when(roleRepository.findByCode(OrganizationRoleSeeder.ORG_DEVELOPER_CODE))
                .thenReturn(Optional.of(developerRole));

        Membership updated = membershipService.updateRole(
                organizationId,
                membershipId,
                OrganizationRoleSeeder.ORG_DEVELOPER_CODE
        );

        assertThat(updated).isSameAs(membership);
        verify(membershipRepository, never()).save(any(Membership.class));
        verify(membershipRepository, never()).countByOrganizationIdAndRole_CodeAndStatus(
                any(),
                any(),
                any()
        );
    }

    @Test
    @DisplayName("Should reject demoting last active organization owner")
    void shouldRejectDemotingLastOwner() {
        membership.setRole(ownerRole);

        when(membershipRepository.findByIdAndOrganizationId(membershipId, organizationId))
                .thenReturn(Optional.of(membership));
        when(roleRepository.findByCode(OrganizationRoleSeeder.ORG_DEVELOPER_CODE))
                .thenReturn(Optional.of(developerRole));
        when(membershipRepository.countByOrganizationIdAndRole_CodeAndStatus(
                organizationId,
                OrganizationRoleSeeder.ORG_OWNER_CODE,
                MembershipStatus.ACTIVE
        )).thenReturn(1L);

        assertThatThrownBy(() -> membershipService.updateRole(
                organizationId,
                membershipId,
                OrganizationRoleSeeder.ORG_DEVELOPER_CODE
        ))
                .isInstanceOf(LastOrganizationOwnerException.class);

        verify(membershipRepository, never()).save(any(Membership.class));
    }

    @Test
    @DisplayName("Should treat removed membership as not found on remove")
    void shouldTreatRemovedMembershipAsNotFoundOnRemove() {
        membership.setStatus(MembershipStatus.REMOVED);

        when(orgAuthorizationService.requireCurrentUser()).thenReturn(actor);
        when(membershipRepository.findByIdAndOrganizationId(membershipId, organizationId))
                .thenReturn(Optional.of(membership));

        assertThatThrownBy(() -> membershipService.remove(organizationId, membershipId))
                .isInstanceOf(MembershipNotFoundException.class);

        verify(membershipRepository, never()).save(any(Membership.class));
    }

    private static Role organizationRole(String code, String name) {
        Role role = new Role();
        role.setId(UUID.randomUUID());
        role.setCode(code);
        role.setName(name);
        role.setScopeType(ScopeType.ORGANIZATION);
        role.setSystemRole(true);
        return role;
    }
}
