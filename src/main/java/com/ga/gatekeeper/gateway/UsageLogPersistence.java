package com.ga.gatekeeper.gateway;

import com.ga.gatekeeper.model.UsageLog;
import com.ga.gatekeeper.repository.UsageLogRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
class UsageLogPersistence {

    private final UsageLogRepository usageLogRepository;

    UsageLogPersistence(UsageLogRepository usageLogRepository) {
        this.usageLogRepository = usageLogRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    void save(UsageLog usageLog) {
        usageLogRepository.save(usageLog);
    }
}
