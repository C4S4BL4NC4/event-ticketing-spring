package com.java.eventticketingspring.hold;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** How long a customer keeps a seat while checking out ({@code app.holds.ttl-minutes}). */
@ConfigurationProperties("app.holds")
public record HoldProperties(long ttlMinutes) {

    public Duration ttl() {
        return Duration.ofMinutes(ttlMinutes);
    }
}
