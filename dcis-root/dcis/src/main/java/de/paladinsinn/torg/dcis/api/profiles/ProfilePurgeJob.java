/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.profiles;

import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.dcis.application.port.out.FormerProfilePort;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

/**
 * One run of the purge of closed user profiles and of the expired Discord link codes (ADR-064). Each due profile is
 * purged in a transaction of its own: {@code torg-security} locks it, the purge hook of the DCIS pseudonymizes its
 * DCIS data, and the profile is deleted. A failure rolls back only that profile; the run goes on with the next one,
 * and the next run tries it again. Several replicas may run at the same time: the lock lets only one of them purge a
 * profile. The log names profiles by their id and failures by the class of the exception only, never by its message,
 * which may hold personal data (ADR-022).
 *
 * <p>After the profiles, the run deletes the link codes that expired without use (the codes of the Discord command
 * {@code /link}, ADR-038). The deletion is a condition on the expiry, so replicas that run it at the same time do no
 * harm, and a failure of one part does not stop the other.</p>
 *
 * <p>At last, the run deletes the copies in the former tables whose profile was purged before the purge deleted the copy
 * too ({@link FormerProfilePort#deleteExpired}); after the first run, it finds nothing.</p>
 *
 * @author klenkes74
 * @since 4.1.0
 */
@Slf4j
@RequiredArgsConstructor
public class ProfilePurgeJob implements Runnable {
    @NonNull
    private final AccountLifecycle accounts;
    /** The former tables of the DCIS; the release that drops them removes this step. */
    @NonNull
    private final FormerProfilePort formerProfiles;
    @NonNull
    private final Clock clock;

    @Override
    public void run() {
        purge();
    }

    /**
     * Purges every due profile and deletes the expired link codes and the former copies of purged profiles.
     *
     * @return the counts of the run; the link codes and the former copies are only logged.
     */
    public Result purge() {
        Result result = purgeProfiles();
        purgeExpiredLinkCodes();
        purgeFormerCopies();
        return result;
    }

    private Result purgeProfiles() {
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
                log.warn("Closed user profile not purged; the next run tries again. profile={}, error={}",
                        profile, e.getClass().getName());
            }
        }
        log.info("Purge of closed user profiles finished. due={}, purged={}, failed={}", due.size(), purged, failed);
        return new Result(due.size(), purged, failed);
    }

    private void purgeExpiredLinkCodes() {
        try {
            int expired = accounts.purgeExpiredLinkCodes();
            log.info("Purge of expired link codes finished. expired={}", expired);
        } catch (RuntimeException e) {
            log.warn("Expired link codes not purged; the next run tries again. error={}", e.getClass().getName());
        }
    }

    private void purgeFormerCopies() {
        try {
            int deleted = formerProfiles.deleteExpired(clock.instant());
            log.info("Purge of former copies of purged user profiles finished. deleted={}", deleted);
        } catch (RuntimeException e) {
            log.warn("Former copies of purged user profiles not deleted; the next run tries again. error={}",
                    e.getClass().getName());
        }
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
