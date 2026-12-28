/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.out;

import java.time.Instant;
import java.util.function.ToIntFunction;

/**
 * Driven port: a step of the application at the end of a run of the scheduled purge of closed user profiles (ADR-064),
 * after every due profile. It deletes what belongs to no single purge, for example copies of profiles that an earlier
 * version purged. A step runs outside the transactions of the purges, and a failure does not stop the other steps. What
 * belongs to one profile goes in the transaction of its purge instead ({@link UserProfilePurgeHook}). Several replicas
 * MAY run a step at the same time.
 *
 * @param name   the name of the step in the log.
 * @param action the step: it gets the time of the run and returns the number of deleted rows.
 */
public record ProfilePurgeCleanup(String name, ToIntFunction<Instant> action) {
    /**
     * @param now the time of the run.
     * @return the number of deleted rows.
     */
    public int cleanUp(final Instant now) {
        return action.applyAsInt(now);
    }
}
