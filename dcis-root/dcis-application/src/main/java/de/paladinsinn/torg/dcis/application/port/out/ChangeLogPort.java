/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import de.paladinsinn.torg.dcis.application.port.in.HistoryChanges.Change;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Driven port: the change log of the data objects (ADR-066). It knows no rights and returns every field.
 */
public interface ChangeLogPort {
    /**
     * @param type     the kind of the data object.
     * @param id       the id of the data object.
     * @param revision the revision of a history entry.
     * @return what the revision changed in the data object; empty if it changed nothing in it.
     */
    Optional<RecordedChange> find(HistoryOwnerType type, UUID id, long revision);

    /**
     * @param profile  the id of a user profile.
     * @param revision the revision of a history entry of the profile.
     * @return what the revision changed in the data that only the DCIS keeps for the profile: the fields {@code blacklist}
     *         and {@code commanderFactions}.
     */
    List<Change> findProfileData(UUID profile, long revision);

    /**
     * What a revision changed in a data object.
     *
     * @param created       whether the revision created the data object.
     * @param previousKnown whether the values before the change are known.
     * @param changes       every changed field, internal ones included.
     * @param state         the state after the change; empty fields are {@code null}.
     */
    record RecordedChange(boolean created, boolean previousKnown, List<Change> changes, Map<String, Object> state) {
    }
}
