package com.java.eventticketingspring.hold;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Periodically releases expired holds. Single-instance friendly; the sweep itself is a set of atomic
 * SQL statements, so running two instances is harmless (see README for the ShedLock note).
 */
@Slf4j
@Configuration
@EnableScheduling
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.holds.sweeper.enabled", havingValue = "true", matchIfMissing = true)
public class HoldExpiryScheduler {

    private final HoldExpiryService expiry;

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
