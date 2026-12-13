/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.dto;

import java.util.UUID;

/**
 * Slim reference to a publication used inside list and detail DTOs.
 *
 * @param id    UUID of the publication
 * @param title human-readable title of the publication
 */
public record PublicationRefDto(UUID id, String title) {
}

