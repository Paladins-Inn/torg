/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import java.util.UUID;

/**
 * The manual assignment of the preceding judge.
 *
 * @param judge   the id of the user profile of the judge.
 * @param version the version that the caller read; {@code null} skips the check of concurrent changes.
 */
public record ArbitrationJudgeWriteDto(UUID judge, Integer version) {
}
