/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import org.jspecify.annotations.Nullable;

/**
 * The writable fields of an operative. Players may change name, cosm, occupation, portrait and description of their
 * own operative; XP and notes are ignored unless the caller is ORGA or ADMIN (enforced by the use case).
 * Cosm, XP and notes keep their current value when absent.
 *
 * @param name        the name.
 * @param cosm        the cosm slug.
 * @param occupation  the occupation.
 * @param portraitUrl the portrait: an uploaded image ({@code /images/{uuid}}) or an {@code https://} URL.
 * @param description the public description.
 * @param xp          the XP (ORGA/ADMIN only).
 * @param notes        the internal notes (ORGA/ADMIN only).
 * @param historyEntry the text of the history entry of the change; absent or blank for the default text (ADR-053).
 */
public record OperativeWriteDto(
        @Nullable String name,
        @Nullable String cosm,
        @Nullable String occupation,
        @Nullable String portraitUrl,
        @Nullable String description,
        @Nullable Long xp,
        @Nullable String notes,
        @Nullable String historyEntry
) {
}
