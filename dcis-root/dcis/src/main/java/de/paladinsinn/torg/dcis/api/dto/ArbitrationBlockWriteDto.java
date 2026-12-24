/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import java.util.UUID;

/**
 * A pair of parties to add to the arbitration-blocklist.
 *
 * @param first  one user profile of the pair.
 * @param second the other user profile of the pair.
 */
public record ArbitrationBlockWriteDto(UUID first, UUID second) {
}
