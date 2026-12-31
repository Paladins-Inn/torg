/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import java.util.Collection;
import java.util.UUID;

/**
 * The participation restrictions of the gaming sessions of briefings and reports (ADR-056, ADR-060), read once for one
 * session: the user profiles of its participants, the arbitration-blocklist entries that involve them, and the handlers
 * blocked from the briefing. The participants of a session are its commander and the handlers of the operatives with a
 * confirmed registration.
 *
 * <p>The answers tell only whether a restriction applies, never which one: the use cases answer with the one violation
 * {@code violation.participation-blocked} and log no cause and no other user.</p>
 *
 * @author klenkes74
 * @since 5.0.1
 */
@FunctionalInterface
public interface ParticipationRestrictions {
    /** No restriction applies: the use cases built without the restrictions. */
    ParticipationRestrictions NONE = (briefing, participants) -> Session.OPEN;

    /**
     * @param briefing     the id of the briefing whose handler blocks count; {@code null} for a report.
     * @param participants the ids of the user profiles of the participants; {@code null} entries are ignored.
     * @return the restrictions of the session.
     */
    Session session(UUID briefing, Collection<UUID> participants);

    /** The restrictions of one gaming session. */
    interface Session {
        /** A session without restrictions. */
        Session OPEN = new Session() {
            @Override
            public boolean blocks(final UUID handler) {
                return false;
            }

            @Override
            public boolean isRestricted() {
                return false;
            }
        };

        /**
         * @param handler the id of the user profile of the handler of an operative; {@code null} for an operative
         *                without owner.
         * @return {@code true} if a restriction keeps the handler out of the session.
         */
        boolean blocks(UUID handler);

        /**
         * @return {@code true} if a restriction applies among the participants themselves, for example after a new
         *         blacklist entry; the session cannot take place with them.
         */
        boolean isRestricted();
    }
}
