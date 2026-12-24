/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * A faction in a list of the faction resource (ADR-043).
 *
 * @param slug the slug, for example {@code delphi-council}.
 * @param name the display name: the translation of the catalog bundle, else the stored name.
 * @param cosm the slug of the cosm.
 * @param xp   the XP balance of the faction (ADR-062); {@code null} if unknown.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record FactionSummaryDto(String slug, String name, String cosm, Integer xp) {
}
