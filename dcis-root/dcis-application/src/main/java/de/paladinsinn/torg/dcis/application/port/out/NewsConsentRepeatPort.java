/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Driven port: the planned repetitions of the events of changed consents (ADR-041). Every change joins the transaction
 * of the caller.
 *
 * @author klenkes74
 * @since 4.2.0
 */
public interface NewsConsentRepeatPort {
    /**
     * Plans the repetitions of a changed consent; it replaces the plan of an earlier change.
     *
     * @param operative the id of the operative.
     * @param changed   the time of the change.
     * @param next      the time of the first repetition.
     */
    void plan(UUID operative, Instant changed, Instant next);

    /**
     * Plans the repetitions for every operative with a consent; each plan replaces an earlier one.
     *
     * @param now the time that the repetitions count from; the first one is due at once.
     * @return the number of operatives with a consent.
     */
    int planAll(Instant now);

    /**
     * @param now the time of the run.
     * @return the ids of the operatives with a due repetition.
     */
    List<UUID> findDue(Instant now);

    /**
     * @param operative the id of the operative.
     * @return its plan, if repetitions remain.
     */
    Optional<Plan> find(UUID operative);

    /**
     * Takes the due repetition of a plan and moves the plan on. Only one of several parallel calls succeeds.
     *
     * @param operative the id of the operative.
     * @param due       the time of the repetition as the caller read it.
     * @param next      the time of the next repetition; {@code null} after the last one, which deletes the plan.
     * @return {@code true} if the caller sends the repetition.
     */
    boolean take(UUID operative, Instant due, Instant next);

    /**
     * The plan of the repetitions of an operative.
     *
     * @param changed the time of the change of the consent.
     * @param next    the time of the next repetition.
     */
    record Plan(Instant changed, Instant next) {
    }
}
