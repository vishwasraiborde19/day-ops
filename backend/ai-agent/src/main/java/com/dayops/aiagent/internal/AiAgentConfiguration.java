package com.dayops.aiagent.internal;

import com.dayops.aiagent.AiAgent;
import com.dayops.aiagent.AiProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Creates the AiAgent bean only when {@code dayops.ai.enabled} is true (the default). */
@Configuration
@EnableConfigurationProperties(AiProperties.class)
class AiAgentConfiguration {

    @Bean(destroyMethod = "close")
    @ConditionalOnProperty(prefix = "dayops.ai", name = "enabled", havingValue = "true", matchIfMissing = true)
    ResilientAiAgent aiAgent(AiProperties properties) {
        AiAgent provider = switch (properties.getProvider()) {
            case "stub" -> new StubAiAgent(properties.isSimulateOutage());
            default -> throw new IllegalStateException("Unknown dayops.ai.provider: " + properties.getProvider());
        };
        return new ResilientAiAgent(provider, properties.getTimeout(), properties.getMaxAttempts(),
                properties.getRetryWait());
    }
}
