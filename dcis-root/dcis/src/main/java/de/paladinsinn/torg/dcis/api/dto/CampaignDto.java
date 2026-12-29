/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * The campaign (ADR-062).
 *
 * @param id               the ID.
 * @param slug             the slug; never changed.
 * @param name             the name.
 * @param shortDescription the short description; missing for none.
 * @param ced              the current Core Earth Date, a day without a time zone.
 * @param heroFactions     the slugs of the factions of the heroes, sorted.
 * @param villainFactions  the slugs of the factions of the villains, sorted.
 * @param created          the time of the creation.
 * @param modified         the time of the last change.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record CampaignDto(UUID id, String slug, String name, String shortDescription, LocalDate ced,
                          List<String> heroFactions, List<String> villainFactions, Instant created, Instant modified) {
}
