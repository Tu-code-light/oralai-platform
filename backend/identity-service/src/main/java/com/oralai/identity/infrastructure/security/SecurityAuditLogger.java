package com.oralai.identity.infrastructure.security;

import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class SecurityAuditLogger {
    private static final Logger LOGGER = LoggerFactory.getLogger(SecurityAuditLogger.class);

    public void record(String event, UUID actorId, String target, String outcome) {
        LOGGER.info(
                "security_audit event={} actorId={} target={} outcome={}",
                event,
                actorId == null ? "unknown" : actorId,
                target == null ? "-" : target,
                outcome);
    }
}
