/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex.model;

/**
 * View model for a titled rich-text prose section rendered through {@code Censor} (FR-007, FR-013).
 *
 * @param title   optional section heading (empty string for primary body prose)
 * @param content censored and sanitized HTML
 */
public record RenderedProseSection(String title, SanitizedHtml content) {
}
