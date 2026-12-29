/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.out;

import de.paladinsinn.torg.core.security.application.port.in.ProfileChanges.Change;
import de.paladinsinn.torg.core.security.application.port.out.ProfileExtension.FragmentViewer;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Adds the data that only the application keeps for a user profile, such as a blacklist, to the changes of the history
 * entries (ADR-064, ADR-066).
 */
public interface ProfileChangeExtension {
    /**
     * @param profile  the id of the profile.
     * @param revision the revision of the history entry.
     * @param viewer   the viewer of the history.
     * @return the changes of the data of the application that the viewer may see; empty for none.
     */
    List<Change> changes(UUID profile, long revision, FragmentViewer viewer);

    /**
     * @param field the name of a field.
     * @return its label in the language of the request; empty for a field of somebody else.
     */
    Optional<String> label(String field);

    /**
     * @param field  the name of a field.
     * @param value  one of its values.
     * @param viewer the viewer of the history.
     * @return a readable text of the value in the language of the request; empty for a field of somebody else.
     */
    Optional<String> text(String field, Object value, FragmentViewer viewer);
}
