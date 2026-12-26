package com.oralai.identity.infrastructure.security;

import java.util.Map;
import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "oralai.service-clients")
public record ServiceClientsProperties(Map<String, ServiceClient> clients) {
    public ServiceClientsProperties {
        clients = clients == null ? Map.of() : Map.copyOf(clients);
    }

    public record ServiceClient(String secret, String audience, Set<String> permissions) {
        public ServiceClient {
            permissions = permissions == null ? Set.of() : Set.copyOf(permissions);
        }
    }
}
