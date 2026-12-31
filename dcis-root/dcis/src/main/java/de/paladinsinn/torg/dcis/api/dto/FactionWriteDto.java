/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import org.jspecify.annotations.Nullable;

/**
 * The writable fields of a faction (ADR-043). Creation uses slug, name, description, cosm, and system name; a change
 * uses name, description, and system name only, because slug and cosm never change.
 *
 * @param slug         the slug; only read at creation.
 * @param name         the name.
 * @param description  the description.
 * @param cosm         the slug of the cosm; only read at creation.
 * @param systemName   the system name shown in the UI while the faction is selected; absent or blank for the default.
 * @param historyEntry the text of the history entry of the change; absent or blank for the default text (ADR-053).
 */
public record FactionWriteDto(
        @Nullable String slug,
        @Nullable String name,
        @Nullable String description,
        @Nullable String cosm,
        @Nullable String systemName,
        @Nullable String historyEntry
) {
}
