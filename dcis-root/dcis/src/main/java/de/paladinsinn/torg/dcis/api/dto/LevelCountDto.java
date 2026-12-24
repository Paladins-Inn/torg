/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

/**
 * The count of one success level in the evaluation of a decision point (ADR-062).
 *
 * @param outcome the slug of the success level, for example {@code good}.
 * @param count   the count.
 */
public record LevelCountDto(String outcome, long count) {
}
