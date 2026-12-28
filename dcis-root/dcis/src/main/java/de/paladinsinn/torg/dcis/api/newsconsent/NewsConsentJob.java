/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.newsconsent;

import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * One run of a job over the due items of the consents (ADR-041): the deletion of the evidences after their retention,
 * or the repetition of the events. Each item has a transaction of its own; a failure does not stop the others, and the
 * next run tries it again. Several replicas may run at the same time, because each step checks its condition in the
 * database. The log names a failure by the class of the exception only (ADR-022).
 *
 * @author klenkes74
 * @since 4.2.0
 */
@Slf4j
@RequiredArgsConstructor
public class NewsConsentJob implements Runnable {
    /** The name of the job in the log. */
    @NonNull
    private final String name;
    /** Finds the ids of the due items. */
    @NonNull
    private final Supplier<List<UUID>> due;
    /** Processes one item; tells whether something was done. */
    @NonNull
    private final Predicate<UUID> step;

    @Override
    public void run() {
        runOnce();
    }

    /**
     * Processes every due item.
     *
     * @return the counts of the run.
     */
    public Result runOnce() {
        List<UUID> items;
        try {
            items = due.get();
        } catch (RuntimeException failure) {
            log.warn("Job not started; the next run tries again. job={}, error={}", name, failure.getClass().getName());
            return new Result(0, 0, 0);
        }
        int done = 0;
        int failed = 0;
        for (UUID item : items) {
            try {
                if (step.test(item)) {
                    done++;
                }
            } catch (RuntimeException failure) {
                failed++;
                log.warn("Item not processed; the next run tries again. job={}, item={}, error={}", name, item,
                        failure.getClass().getName());
            }
        }
        log.debug("Job finished. job={}, due={}, done={}, failed={}", name, items.size(), done, failed);
        return new Result(items.size(), done, failed);
    }

    /**
     * The counts of a run.
     *
     * @param due    the items that were due at the start.
     * @param done   the processed items.
     * @param failed the items whose step failed.
     */
    public record Result(int due, int done, int failed) {
    }
}
