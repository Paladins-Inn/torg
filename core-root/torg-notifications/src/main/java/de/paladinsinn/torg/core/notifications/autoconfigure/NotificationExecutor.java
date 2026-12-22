/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.autoconfigure;

import de.paladinsinn.torg.core.notifications.service.NotificationTaskDecorator;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

/**
 * The bounded executor of the deliveries. It is no {@link TaskScheduler} bean of its own, so it does not replace the
 * scheduler of the application. Its tasks run with the {@link NotificationTaskDecorator}.
 */
public class NotificationExecutor implements DisposableBean {
    private static final int AWAIT_TERMINATION_SECONDS = 30;

    private final ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();

    public NotificationExecutor(int threads) {
        scheduler.setPoolSize(threads);
        scheduler.setThreadNamePrefix("torg-notifications-");
        scheduler.setTaskDecorator(new NotificationTaskDecorator());
        scheduler.setWaitForTasksToCompleteOnShutdown(true);
        scheduler.setAwaitTerminationSeconds(AWAIT_TERMINATION_SECONDS);
        scheduler.initialize();
    }

    /** @return the scheduler of the deliveries */
    public TaskScheduler scheduler() {
        return scheduler;
    }

    @Override
    public void destroy() {
        scheduler.shutdown();
    }
}
