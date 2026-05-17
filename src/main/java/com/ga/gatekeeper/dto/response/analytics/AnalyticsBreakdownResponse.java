package com.ga.gatekeeper.dto.response.analytics;

import java.util.List;

public record AnalyticsBreakdownResponse<T>(List<T> items) {
}
