/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

/**
 * The writable fields of a faction (ADR-043). Creation uses slug, name, and description; a change uses name and
 * description only, because the slug never changes.
 *
 * @param slug         the slug; only read at creation.
 * @param name         the name.
 * @param description  the description.
 * @param historyEntry the text of the history entry of the change; absent or blank for the default text (ADR-053).
 */
public record FactionWriteDto(
        String slug,
        String name,
        String description,
        String historyEntry
) {
}
