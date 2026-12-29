/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.out;

import de.paladinsinn.torg.core.security.application.port.in.ProfileChanges.Change;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Driven port: the change log of the user profiles (ADR-066). It knows no rights and returns every field.
 */
public interface ProfileChangeLogPort {
    /**
     * @param profile  the id of the profile.
     * @param revision the revision of a history entry.
     * @return what the revision changed in the profile; empty if it changed nothing in it.
     */
    Optional<RecordedChange> find(UUID profile, long revision);

    /**
     * @param profile  the id of the profile.
     * @param revision a revision, which need not change the profile itself.
     * @return whether the profile was publicly visible after the revision, from its last state until then; {@code false} if the
     *         change log does not know it.
     */
    boolean wasPubliclyVisible(UUID profile, long revision);

    /**
     * What a revision changed in a profile.
     *
     * @param created         whether the revision created the profile.
     * @param previousKnown   whether the values before the change are known.
     * @param changes         every changed field, internal ones included.
     */
    record RecordedChange(boolean created, boolean previousKnown, List<Change> changes) {
    }
}
