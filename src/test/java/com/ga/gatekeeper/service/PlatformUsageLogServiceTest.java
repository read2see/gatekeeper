package com.ga.gatekeeper.service;

import com.ga.gatekeeper.dto.mapper.UsageLogMapper;
import com.ga.gatekeeper.dto.response.usagelog.PlatformUsageLogResponse;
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
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;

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
class PlatformUsageLogServiceTest {

    @Mock
    private PermissionService permissionService;

    @Mock
    private UsageLogRepository usageLogRepository;

    @Mock
    private UsageLogMapper usageLogMapper;

    @Mock
    private Authentication authentication;

    private PlatformUsageLogService platformUsageLogService;

    private UUID organizationId;
    private UUID usageLogId;

    @BeforeEach
    void setUp() {
        platformUsageLogService = new PlatformUsageLogService(
                permissionService,
                usageLogRepository,
                usageLogMapper
        );

        organizationId = UUID.randomUUID();
        usageLogId = UUID.randomUUID();
    }

    @Test
    @DisplayName("Should list usage logs after platform permission check")
    void shouldListUsageLogsAfterPermissionCheck() {
        Pageable pageable = Pageable.unpaged();
        UsageLog usageLog = new UsageLog();
        usageLog.setId(usageLogId);
        PlatformUsageLogResponse response = new PlatformUsageLogResponse(
                usageLogId,
                organizationId,
                "Acme Corp",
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
        when(usageLogMapper.toPlatformUsageLogResponses(page.getContent())).thenReturn(List.of(response));

        var result = platformUsageLogService.list(
                authentication,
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
                null,
                null
        );

        assertThat(result.items()).containsExactly(response);
        verify(permissionService).requirePlatformPermission(authentication, PermissionCodes.PLATFORM_LOGS_VIEW);
    }

    @Test
    @DisplayName("Should propagate access denied from permission check on list")
    void shouldPropagateAccessDeniedOnList() {
        doThrow(new AccessDeniedException("Access is denied"))
                .when(permissionService)
                .requirePlatformPermission(authentication, PermissionCodes.PLATFORM_LOGS_VIEW);

        assertThatThrownBy(() -> platformUsageLogService.list(
                authentication,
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
                null,
                null
        )).isInstanceOf(AccessDeniedException.class);

        verify(usageLogRepository, never()).findAll(any(Specification.class), any(Pageable.class));
    }

    @Test
    @DisplayName("Should return usage log by id without organization scope")
    void shouldReturnUsageLogById() {
        UsageLog usageLog = new UsageLog();
        usageLog.setId(usageLogId);
        PlatformUsageLogResponse response = new PlatformUsageLogResponse(
                usageLogId,
                organizationId,
                "Acme Corp",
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

        when(usageLogRepository.findById(usageLogId)).thenReturn(Optional.of(usageLog));
        when(usageLogMapper.toPlatformUsageLogResponse(usageLog)).thenReturn(response);

        PlatformUsageLogResponse result = platformUsageLogService.get(authentication, usageLogId);

        assertThat(result).isSameAs(response);
        verify(permissionService).requirePlatformPermission(authentication, PermissionCodes.PLATFORM_LOGS_VIEW);
        verify(usageLogRepository).findById(usageLogId);
    }

    @Test
    @DisplayName("Should throw when usage log is missing")
    void shouldThrowWhenUsageLogNotFound() {
        when(usageLogRepository.findById(usageLogId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> platformUsageLogService.get(authentication, usageLogId))
                .isInstanceOf(UsageLogNotFoundException.class);
    }

    @Test
    @DisplayName("Should propagate access denied from permission check on get")
    void shouldPropagateAccessDeniedOnGet() {
        doThrow(new AccessDeniedException("Access is denied"))
                .when(permissionService)
                .requirePlatformPermission(authentication, PermissionCodes.PLATFORM_LOGS_VIEW);

        assertThatThrownBy(() -> platformUsageLogService.get(authentication, usageLogId))
                .isInstanceOf(AccessDeniedException.class);

        verify(usageLogRepository, never()).findById(any());
    }
}
