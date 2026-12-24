/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;
import java.util.UUID;

/**
 * The submitted fields of the edit form of a user profile (ADR-056).
 *
 * @param version         the version the user opened.
 * @param name            the name.
 * @param publiclyVisible the check box; {@code null} if not checked.
 * @param blacklist       the ids of the blocked profiles; {@code null} if none is selected.
 * @param historyEntry    the text of the history entry; blank for the default text (ADR-053).
 * @param timeZone        the IANA id of the time zone of the web UI (ADR-044); {@code null} keeps the stored zone.
 */
public record UserProfileFormInput(Integer version, String name, Boolean publiclyVisible, List<UUID> blacklist,
                                   String historyEntry, String timeZone) {
    // Explicit constructor: it keeps the form without time zone (tests, older callers); the stored zone stays.
    public UserProfileFormInput(final Integer version, final String name, final Boolean publiclyVisible,
                                final List<UUID> blacklist, final String historyEntry) {
        this(version, name, publiclyVisible, blacklist, historyEntry, null);
    }

    /**
     * @return whether the check box was checked.
     */
    public boolean visible() {
        return Boolean.TRUE.equals(publiclyVisible);
    }

    /**
     * @return the selected ids; empty if none is selected.
     */
    public List<UUID> blocked() {
        return blacklist == null ? List.of() : blacklist;
    }
}
