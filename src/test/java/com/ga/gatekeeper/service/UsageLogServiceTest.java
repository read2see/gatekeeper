package com.ga.gatekeeper.service;

import com.ga.gatekeeper.dto.mapper.UsageLogMapper;
import com.ga.gatekeeper.dto.response.usagelog.UsageLogResponse;
import com.ga.gatekeeper.exception.OrganizationAccessDeniedException;
import com.ga.gatekeeper.exception.UsageLogNotFoundException;
import com.ga.gatekeeper.model.HttpMethod;
import com.ga.gatekeeper.model.PermissionCodes;
import com.ga.gatekeeper.model.UsageLog;
import com.ga.gatekeeper.repository.UsageLogRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UsageLogServiceTest {

    @Mock
    private OrgAuthorizationService orgAuthorizationService;

    @Mock
    private UsageLogRepository usageLogRepository;

    @Mock
    private UsageLogMapper usageLogMapper;

    private UsageLogService usageLogService;

    private UUID organizationId;
    private UUID logId;

    @BeforeEach
    void setUp() {
        usageLogService = new UsageLogService(
                orgAuthorizationService,
                usageLogRepository,
                usageLogMapper
        );

        organizationId = UUID.randomUUID();
        logId = UUID.randomUUID();
    }

    @Test
    @DisplayName("Should list usage logs after permission check")
    void shouldListUsageLogsAfterPermissionCheck() {
        Pageable pageable = Pageable.unpaged();
        UsageLog usageLog = new UsageLog();
        usageLog.setId(logId);
        UsageLogResponse response = new UsageLogResponse(
                logId,
                UUID.randomUUID(),
                "Payments API",
                UUID.randomUUID(),
                "Mobile App",
                UUID.randomUUID(),
                "Production Key",
                "req-1",
                HttpMethod.GET,
                "/v1/transactions/1",
                "http://upstream/v1/transactions/1",
                200,
                15,
                false,
                "127.0.0.1",
                "JUnit",
                null,
                LocalDateTime.now()
        );

        Page<UsageLog> page = new PageImpl<>(List.of(usageLog));
        when(usageLogRepository.findAll(any(Specification.class), eq(pageable))).thenReturn(page);
        when(usageLogMapper.toUsageLogResponses(page.getContent())).thenReturn(List.of(response));

        var result = usageLogService.list(
                organizationId,
                pageable,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null
        );

        assertThat(result.items()).containsExactly(response);
        verify(orgAuthorizationService).requireOrgPermission(organizationId, PermissionCodes.ORG_USAGE_LOGS_VIEW);
    }

    @Test
    @DisplayName("Should propagate access denied from permission check on list")
    void shouldPropagateAccessDeniedOnList() {
        doThrow(new OrganizationAccessDeniedException())
                .when(orgAuthorizationService)
                .requireOrgPermission(organizationId, PermissionCodes.ORG_USAGE_LOGS_VIEW);

        assertThatThrownBy(() -> usageLogService.list(
                organizationId,
                Pageable.unpaged(),
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null
        )).isInstanceOf(OrganizationAccessDeniedException.class);

        verify(usageLogRepository, never()).findAll(any(Specification.class), any(Pageable.class));
    }

    @Test
    @DisplayName("Should return usage log scoped to organization")
    void shouldReturnUsageLogScopedToOrganization() {
        UsageLog usageLog = new UsageLog();
        usageLog.setId(logId);

        when(usageLogRepository.findByIdAndOrganizationId(logId, organizationId))
                .thenReturn(Optional.of(usageLog));

        UsageLog result = usageLogService.get(organizationId, logId);

        assertThat(result).isSameAs(usageLog);
        verify(orgAuthorizationService).requireOrgPermission(organizationId, PermissionCodes.ORG_USAGE_LOGS_VIEW);
    }

    @Test
    @DisplayName("Should throw when usage log is missing or belongs to another organization")
    void shouldThrowWhenUsageLogNotFound() {
        when(usageLogRepository.findByIdAndOrganizationId(logId, organizationId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> usageLogService.get(organizationId, logId))
                .isInstanceOf(UsageLogNotFoundException.class);
    }

    @Test
    @DisplayName("Should propagate access denied from permission check on get")
    void shouldPropagateAccessDeniedOnGet() {
        doThrow(new OrganizationAccessDeniedException())
                .when(orgAuthorizationService)
                .requireOrgPermission(organizationId, PermissionCodes.ORG_USAGE_LOGS_VIEW);

        assertThatThrownBy(() -> usageLogService.get(organizationId, logId))
                .isInstanceOf(OrganizationAccessDeniedException.class);

        verify(usageLogRepository, never()).findByIdAndOrganizationId(any(), any());
    }
}
