package com.ga.gatekeeper.service;

import com.ga.gatekeeper.dto.mapper.PageMetaFactory;
import com.ga.gatekeeper.dto.mapper.UsageLogMapper;
import com.ga.gatekeeper.dto.response.ListResponse;
import com.ga.gatekeeper.dto.response.usagelog.UsageLogResponse;
import com.ga.gatekeeper.exception.UsageLogNotFoundException;
import com.ga.gatekeeper.model.HttpMethod;
import com.ga.gatekeeper.model.PermissionCodes;
import com.ga.gatekeeper.model.UsageLog;
import com.ga.gatekeeper.repository.UsageLogRepository;
import com.ga.gatekeeper.specification.UsageLogSpecification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class UsageLogService {

    private final OrgAuthorizationService orgAuthorizationService;
    private final UsageLogRepository usageLogRepository;
    private final UsageLogMapper usageLogMapper;

    public UsageLogService(
            OrgAuthorizationService orgAuthorizationService,
            UsageLogRepository usageLogRepository,
            UsageLogMapper usageLogMapper
    ) {
        this.orgAuthorizationService = orgAuthorizationService;
        this.usageLogRepository = usageLogRepository;
        this.usageLogMapper = usageLogMapper;
    }

    public ListResponse<UsageLogResponse> list(
            UUID organizationId,
            Pageable pageable,
            UUID serviceId,
            UUID consumerId,
            UUID apiKeyId,
            Integer statusCode,
            Boolean rateLimited,
            HttpMethod method,
            String errorCode,
            LocalDateTime createdFrom,
            LocalDateTime createdTo,
            String search
    ) {
        orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_USAGE_LOGS_VIEW);

        Specification<UsageLog> spec = UsageLogSpecification.forOrganization(organizationId)
                .and(UsageLogSpecification.withSearchCriteria(
                        serviceId,
                        consumerId,
                        apiKeyId,
                        statusCode,
                        rateLimited,
                        method,
                        errorCode,
                        createdFrom,
                        createdTo
                ))
                .and(UsageLogSpecification.withGeneralSearch(search));

        Page<UsageLog> page = usageLogRepository.findAll(spec, pageable);
        List<UsageLogResponse> items = usageLogMapper.toUsageLogResponses(page.getContent());

        return new ListResponse<>(items, PageMetaFactory.from(page));
    }

    public UsageLog get(UUID organizationId, UUID logId) {
        orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_USAGE_LOGS_VIEW);

        return usageLogRepository.findByIdAndOrganizationId(logId, organizationId)
                .orElseThrow(UsageLogNotFoundException::new);
    }
}
