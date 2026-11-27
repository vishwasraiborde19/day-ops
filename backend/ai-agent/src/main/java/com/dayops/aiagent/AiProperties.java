package com.dayops.aiagent;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/** Settings under {@code dayops.ai.*}. */
@ConfigurationProperties(prefix = "dayops.ai")
public class AiProperties {

    /** Master switch; when false no AiAgent bean exists and callers use templates. */
    private boolean enabled = true;
    /** Which provider to use. Only "stub" ships today. */
    private String provider = "stub";
    private Duration timeout = Duration.ofSeconds(3);
    private int maxAttempts = 3;
    private Duration retryWait = Duration.ofMillis(200);
    /** Makes the stub fail every call, to exercise retry and fallback paths. */
    private boolean simulateOutage = false;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
    }

    public Duration getTimeout() {
        return timeout;
    }

    public void setTimeout(Duration timeout) {
        this.timeout = timeout;
    }

    public int getMaxAttempts() {
        return maxAttempts;
    }

    public void setMaxAttempts(int maxAttempts) {
        this.maxAttempts = maxAttempts;
    }

    public Duration getRetryWait() {
        return retryWait;
    }

    public void setRetryWait(Duration retryWait) {
        this.retryWait = retryWait;
    }

    public boolean isSimulateOutage() {
        return simulateOutage;
    }

    public void setSimulateOutage(boolean simulateOutage) {
        this.simulateOutage = simulateOutage;
    }
}
