/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.dto;

/**
 * A product that grants access to a teased catalog entry.
 *
 * @param codexId     the product's codex id
 * @param publication the publication of the product, or {@code null} if none is known
 */
public record RequiredProductDto(String codexId, PublicationRefDto publication) {
}
