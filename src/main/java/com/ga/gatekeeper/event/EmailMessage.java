package com.ga.gatekeeper.event;

import java.util.Map;

public record EmailMessage(
        String to,
        String subject,
        String templateName,
        Map<String, Object> variables
) {
}
