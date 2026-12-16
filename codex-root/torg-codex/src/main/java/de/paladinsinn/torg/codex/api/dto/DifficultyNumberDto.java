/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.dto;

/**
 * DTO for a difficulty number (DN) – either a standard keyword or a free-form expression.
 *
 * @param level the standard keyword of the difficulty number, if it has one.
 * @param text  the difficulty number as text, for example a free-form expression.
 */
public record DifficultyNumberDto(
        String level,
        String text) {
}
