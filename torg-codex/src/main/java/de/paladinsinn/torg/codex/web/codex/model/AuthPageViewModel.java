/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex.model;

/**
 * View model for dedicated reader authentication pages ({@code /login} and {@code /logout}, FR-014).
 *
 * @param nav             shared global navigation model
 * @param errorMessage    optional validation/authentication error message
 * @param signedOutBanner whether to display a signed-out confirmation banner
 */
public record AuthPageViewModel(
        NavContextViewModel nav,
        String errorMessage,
        boolean signedOutBanner) {
}
