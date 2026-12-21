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
 * @param created     when the faction was created.
 * @param modified    when the faction was last modified.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record FactionDetailDto(
        UUID id,
        String slug,
        String name,
        String description,
        OffsetDateTime created,
        OffsetDateTime modified
) {
}
