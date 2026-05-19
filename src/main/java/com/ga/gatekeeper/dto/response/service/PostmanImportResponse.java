package com.ga.gatekeeper.dto.response.service;

import java.util.List;

public record PostmanImportResponse(
        ApiServiceResponse service,
        int routesCreated,
        int routesUpdated,
        int routesSkipped,
        List<PostmanImportIssue> issues
) {
}
