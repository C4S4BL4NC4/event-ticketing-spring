package com.java.eventticketingspring.hold;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Periodically releases expired holds. Single-instance friendly; the sweep itself is a set of atomic
 * SQL statements, so running two instances is harmless (see README for the ShedLock note).
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "app.holds.sweeper.enabled", havingValue = "true", matchIfMissing = true)
public class HoldExpiryScheduler {

    private static final Logger log = LoggerFactory.getLogger(HoldExpiryScheduler.class);

    private final HoldExpiryService expiry;

    public HoldExpiryScheduler(HoldExpiryService expiry) {
        this.expiry = expiry;
    }

    @Scheduled(fixedDelayString = "${app.holds.sweep-interval-ms:30000}")
    public void sweep() {
        try {
            int released = expiry.expireStaleHolds();
            if (released > 0) {
                log.info("Released {} expired seat hold(s)", released);
            }
        } catch (RuntimeException e) {
            // Never let one failed sweep kill the schedule.
            log.error("Hold expiry sweep failed", e);
        }
    }
}
