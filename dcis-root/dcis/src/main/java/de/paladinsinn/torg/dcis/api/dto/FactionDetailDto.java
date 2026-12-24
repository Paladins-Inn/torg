/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * A single faction (ADR-043). A deleted faction is never delivered.
 *
 * @param id          the id.
 * @param slug        the slug; set at creation and never changed.
 * @param name        the display name: the translation of the catalog bundle, else the stored name.
 * @param description the description, if set.
 * @param cosm        the slug of the cosm, as used in the Torg Codex; set at creation and never changed.
 * @param cosmId      the ID of the cosm in the Torg Codex; set with the cosm and never changed.
 * @param systemName  the system name shown in the UI while the faction is selected, if set.
 * @param created     when the faction was created.
 * @param modified    when the faction was last modified.
 * @param logo        the logo, if set (ADR-042).
 * @param favicon     the favicon, a square PNG image, if set.
 * @param symbol      the symbol image, if set.
 * @param xp          the XP balance of the faction (ADR-062); {@code null} if unknown.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record FactionDetailDto(
        UUID id,
        String slug,
        String name,
        String description,
        String cosm,
        UUID cosmId,
        String systemName,
        OffsetDateTime created,
        OffsetDateTime modified,
        FactionImageDto logo,
        FactionImageDto favicon,
        FactionImageDto symbol,
        Integer xp
) {
}
