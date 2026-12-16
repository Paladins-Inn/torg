/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.dto;

import java.util.UUID;

/**
 * Lightweight reference to a {@link de.paladinsinn.torg.codex.data.model.Cosm}.
 *
 * @param id   UUID of the cosm
 * @param name human-readable name of the cosm
 */
public record CosmRefDto(
        UUID id,
        String name) {
}
