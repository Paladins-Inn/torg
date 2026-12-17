/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.domain.rules;

/**
 * The difficulty number (DN) of a Torg Eternity test: its level, for example {@code Standard} or a number, and an
 * optional explanation.
 *
 * <p>Part of the Torg rules kernel (ADR-033).</p>
 *
 * @param level the difficulty level
 * @param text  the explanation of the difficulty, may be {@code null}
 */
public record DifficultyNumber(String level, String text) {
}
