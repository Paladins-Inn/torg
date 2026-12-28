/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.newsconsent;

import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.Trigger;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

/**
 * Runs a {@link NewsConsentJob} on its schedule, in one thread of its own. The scheduler is no bean, so it does not
 * become the task scheduler of the application; closing the schedule stops it.
 *
 * @author klenkes74
 * @since 4.2.0
 */
@Slf4j
public class NewsConsentSchedule implements AutoCloseable {
    private final ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();

    /**
     * Starts the schedule.
     *
     * @param job     the job.
     * @param trigger when the job runs.
     * @param name    the name of the job, for the thread and the log.
     */
    public NewsConsentSchedule(final Runnable job, final Trigger trigger, final String name) {
        scheduler.setPoolSize(1);
        scheduler.setThreadNamePrefix("dcis-news-consent-" + name + "-");
        scheduler.initialize();
        scheduler.schedule(job, trigger);
        log.info("Job of the news consents scheduled. job={}, trigger={}", name, trigger);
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
