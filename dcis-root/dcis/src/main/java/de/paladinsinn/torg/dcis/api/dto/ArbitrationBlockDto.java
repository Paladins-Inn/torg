/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import java.util.UUID;

/**
 * A pair of user profiles of the arbitration-blocklist (ADR-060). The pair is ordered: {@code first} is the smaller id.
 *
 * @param first   one user profile of the pair.
 * @param second  the other user profile of the pair.
 * @param addedBy the user profile that added the entry.
 */
public record ArbitrationBlockDto(UUID first, UUID second, UUID addedBy) {
}
