/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

import java.util.UUID;

/**
 * Driving port: the values before and after the action of a history entry of a user profile (ADR-053, ADR-066).
 */
@FunctionalInterface
public interface ProfileHistoryChangeQuery {
    /**
     * Compares the profile before and after the action of an entry. The reader gets at most what the reader may see on the
     * entry and on the profile; a field that the rules do not name is left out.
     *
     * @param profile the id of the profile.
     * @param entry   the id of an entry of its history.
     * @param caller  the reader.
     * @return the changes, which may have no field.
     * @throws ProfileNotFoundException             if the profile does not exist or the caller may not read its history.
     * @throws ProfileHistoryEntryNotFoundException if the entry does not exist, the caller may not read it, or it has no
     *                                              revision.
     */
    ProfileChanges changes(UUID profile, UUID entry, SecurityCaller caller);
}
