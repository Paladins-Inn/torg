/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.jobs;

import de.paladinsinn.torg.cen.application.port.in.ExpiryCommand;
import org.springframework.scheduling.annotation.Scheduled;

import java.util.Objects;

/**
 * Runs the expiry of drafts and source copies on the schedule {@code cen.drafts.expiry-cron} (ADR-065). Every replica
 * runs it; the deletions are idempotent, so a parallel run deletes nothing twice.
 */
public class ExpiryJob {
    private final ExpiryCommand expiry;

    /**
     * @param expiry the expiry use case.
     */
    public ExpiryJob(final ExpiryCommand expiry) {
        this.expiry = Objects.requireNonNull(expiry, "expiry");
    }

    /**
     * Deletes the expired drafts and the source copies whose retention is over.
     *
     * @return the result of the run.
     */
    @Scheduled(cron = "${cen.drafts.expiry-cron:0 30 3 * * *}", zone = "UTC")
    public ExpiryCommand.ExpiryResult run() {
        return expiry.expire();
    }
}
