/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.profiles;

import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;

import java.util.List;
import java.util.UUID;

/**
 * Purges the closed user profiles whose retention is over, on the schedule {@code cen.profile-purge.cron} (ADR-064,
 * ADR-065), like the job of the DCIS. Each due profile is purged in a transaction of its own; a failure rolls back only
 * that profile, and the next run tries it again. Several replicas may run at the same time: the lock of
 * {@code torg-security} lets only one of them purge a profile. The log names a profile by its id and a failure by the
 * class of the exception, never by its message, which may hold personal data (ADR-022).
 */
@Slf4j
@RequiredArgsConstructor
public class ProfilePurgeJob {
    private final AccountLifecycle accounts;

    /**
     * Purges every due profile.
     *
     * @return the counts of the run.
     */
    @Scheduled(cron = "${cen.profile-purge.cron:0 30 3 * * *}", zone = "UTC")
    public Result run() {
        List<UUID> due;
        try {
            due = accounts.findPurgeDue();
        } catch (RuntimeException e) {
            log.warn("Purge of closed user profiles not started. error={}", e.getClass().getName());
            return new Result(0, 0, 0);
        }
        int purged = 0;
        int failed = 0;
        for (UUID profile : due) {
            try {
                if (accounts.purge(profile)) {
                    purged++;
                }
            } catch (RuntimeException e) {
                failed++;
                log.warn("Closed user profile not purged; the next run tries again. profile={}, error={}", profile,
                        e.getClass().getName());
            }
        }
        log.info("Purge of closed user profiles finished. due={}, purged={}, failed={}", due.size(), purged, failed);
        return new Result(due.size(), purged, failed);
    }

    /**
     * The counts of a run.
     *
     * @param due    the profiles that were due at the start.
     * @param purged the purged profiles.
     * @param failed the profiles whose purge failed.
     */
    public record Result(int due, int purged, int failed) {
    }
}
