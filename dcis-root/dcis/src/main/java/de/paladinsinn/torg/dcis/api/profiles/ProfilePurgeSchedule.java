/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.profiles;

import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.scheduling.support.CronTrigger;

import java.time.ZoneOffset;

/**
 * Runs the {@link ProfilePurgeJob} on its cron schedule in UTC, in one thread of its own. The scheduler is no bean, so
 * it does not become the task scheduler of the application; closing the schedule stops it.
 *
 * @author klenkes74
 * @since 4.1.0
 */
@Slf4j
public class ProfilePurgeSchedule implements AutoCloseable {
    private final ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();

    /**
     * Starts the schedule.
     *
     * @param job  the purge.
     * @param cron the Spring cron expression, evaluated in UTC.
     */
    public ProfilePurgeSchedule(final Runnable job, final String cron) {
        CronTrigger trigger = new CronTrigger(cron, ZoneOffset.UTC);
        scheduler.setPoolSize(1);
        scheduler.setThreadNamePrefix("dcis-profile-purge-");
        scheduler.initialize();
        scheduler.schedule(job, trigger);
        log.info("Purge of closed user profiles scheduled. cron={}", cron);
    }

    /**
     * @return {@code true} while the schedule runs.
     */
    public boolean isRunning() {
        return !scheduler.getScheduledExecutor().isShutdown();
    }

    @Override
    public void close() {
        scheduler.shutdown();
    }
}
