/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.util.UUID;

/**
 * The subject of an arbitration (ADR-060): the debrief, the report, the arbitration whose judge is challenged, or the
 * arbitration and the user pair of a challenged entry of the arbitration-blocklist.
 *
 * @param type   what the arbitration is about.
 * @param id     the id of the debrief or report, or of the arbitration whose judge or blocklist entry is challenged.
 * @param first  one user profile of the challenged blocklist entry; {@code null} for the other types.
 * @param second the other user profile of the challenged blocklist entry; {@code null} for the other types.
 * @author klenkes74
 * @since 2.2.0
 */
public record ArbitrationSubject(ArbitrationSubjectType type, UUID id, UUID first, UUID second) {
    /**
     * @param debrief the id of the debrief.
     * @return the subject that challenges the debrief.
     */
    public static ArbitrationSubject debrief(final UUID debrief) {
        return new ArbitrationSubject(ArbitrationSubjectType.DEBRIEF, debrief, null, null);
    }

    /**
     * @param report the id of the report.
     * @return the subject that challenges the report.
     */
    public static ArbitrationSubject report(final UUID report) {
        return new ArbitrationSubject(ArbitrationSubjectType.REPORT, report, null, null);
    }

    /**
     * @param arbitration the id of the arbitration whose preceding judge is challenged.
     * @return the subject that challenges the judge.
     */
    public static ArbitrationSubject judge(final UUID arbitration) {
        return new ArbitrationSubject(ArbitrationSubjectType.JUDGE, arbitration, null, null);
    }

    /**
     * @param arbitration the id of the arbitration that holds the blocklist entry.
     * @param one         one user profile of the entry.
     * @param other       the other user profile of the entry.
     * @return the subject that challenges the blocklist entry.
     */
    public static ArbitrationSubject blocklistEntry(final UUID arbitration, final UUID one, final UUID other) {
        return new ArbitrationSubject(ArbitrationSubjectType.BLOCKLIST_ENTRY, arbitration, one, other);
    }

    /**
     * @return {@code true} if the subject names a type and an id, and a blocklist entry names two different user
     *         profiles.
     */
    public boolean isComplete() {
        if (type == null || id == null) {
            return false;
        }
        return type != ArbitrationSubjectType.BLOCKLIST_ENTRY
                || (first != null && second != null && !first.equals(second));
    }
}
