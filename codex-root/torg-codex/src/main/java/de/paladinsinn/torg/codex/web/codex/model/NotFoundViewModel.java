/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex.model;

/**
 * View model for reader-themed 404 Not Found and safe error screens (FR-012).
 *
 * @param nav     shared global navigation model
 * @param title   heading text
 * @param message user-facing explanation
 */
public record NotFoundViewModel(
        NavContextViewModel nav,
        String title,
        String message) {
}
