/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import java.util.UUID;

/**
 * The manual assignment of the preceding judge.
 *
 * @param judge         the id of the user profile of the judge.
 * @param expectedJudge the preceding judge that the caller read; {@code null} for none. Another judge is refused.
 */
public record ArbitrationJudgeWriteDto(UUID judge, UUID expectedJudge) {
}
