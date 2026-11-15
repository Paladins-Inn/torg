/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.dto;

import java.util.List;
import java.util.UUID;

/**
 * Purchase teaser returned with {@code 403 Forbidden} for a catalog entry the caller does not
 * own (ADR-019). It deliberately carries no protected entry data.
 *
 * @param id               the requested entry id
 * @param name             the entry display name
 * @param type             the catalog area tag (e.g. {@code spell}, {@code spell-list}, {@code group})
 * @param requiredProducts the products that grant access, sorted by codex id; never empty
 */
public record EntryTeaserDto(UUID id, String name, String type, List<RequiredProductDto> requiredProducts) {
}
