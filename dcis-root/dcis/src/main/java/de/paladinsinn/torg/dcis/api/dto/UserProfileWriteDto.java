/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import java.util.List;
import java.util.UUID;

/**
 * The editable fields of a user profile (ADR-056). The body replaces name, visibility, and blacklist; identity, email
 * address, Discord ID, and roles never change with it.
 *
 * @param name            the new name.
 * @param publiclyVisible whether everyone may see the profile; {@code null} counts as {@code false}.
 * @param blacklist       the ids of the blocked profiles; {@code null} clears the blacklist.
 * @param commanderFactions the slugs of the factions for which a commander runs missions and notes to operatives;
 *                       {@code null} keeps the stored ones. Only the owner and an admin change them.
 * @param historyEntry    the text of the history entry of the change; absent or blank for the default text (ADR-053).
 * @param timeZone        the IANA id of the time zone in which the web UI shows times to the user, for example
 *                        {@code Europe/Berlin} (ADR-044); {@code null} keeps the stored zone. The REST API itself
 *                        always uses UTC.
 */
public record UserProfileWriteDto(
        String name,
        Boolean publiclyVisible,
        List<UUID> blacklist,
        List<String> commanderFactions,
        String historyEntry,
        String timeZone
) {
    // Explicit constructor: a body without time zone (older clients, tests) keeps the stored zone.
    public UserProfileWriteDto(final String name, final Boolean publiclyVisible,
                               final List<UUID> blacklist, final List<String> commanderFactions,
                               final String historyEntry) {
        this(name, publiclyVisible, blacklist, commanderFactions, historyEntry, null);
    }
}
