/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Driving port of the system: a user puts profiles on the blacklist of the own profile (ADR-056), and some of them
 * preside over active arbitrations of which the user is a party (ADR-060). The standing rule stays: blacklists count at
 * the assignment and at a change of the parties, so the judge keeps the case. The notice writes a history entry to each
 * such arbitration. The user profile use case calls it in the transaction of the change.
 *
 * @author klenkes74
 * @since 2.2.0
 */
public interface ArbitrationBlacklistNotice {
    /** Notes nothing; for the use cases that are wired without arbitrations. */
    ArbitrationBlacklistNotice NONE = new ArbitrationBlacklistNotice() {
        @Override
        public List<UUID> affected(final UUID party, final Collection<UUID> blocked) {
            return List.of();
        }

        @Override
        public List<UUID> judgesStay(final OperativeCaller caller, final UUID party,
                                     final Collection<UUID> blocked) {
            return List.of();
        }
    };

    /**
     * @param party   the id of the user profile that puts profiles on its blacklist.
     * @param blocked the ids of the profiles on the blacklist.
     * @return the ids of the active arbitrations that the party takes part in and that one of the profiles presides
     *         over, in the order of their ids; empty if none.
     */
    List<UUID> affected(UUID party, Collection<UUID> blocked);

    /**
     * Writes one history entry to every active arbitration that the party takes part in and that a newly blacklisted
     * profile presides over. An arbitration that is deleted or concluded is not affected.
     *
     * @param caller  the user who changes the blacklist; the creator of the entries.
     * @param party   the id of the user profile whose blacklist got the new entries.
     * @param blocked the ids of the profiles that were added to the blacklist.
     * @return the ids of the affected arbitrations, in the order of their judges and ids; empty if none is affected.
     */
    List<UUID> judgesStay(OperativeCaller caller, UUID party, Collection<UUID> blocked);
}
