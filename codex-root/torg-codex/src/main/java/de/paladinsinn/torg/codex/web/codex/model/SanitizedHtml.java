/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex.model;

/**
 * Type-safe wrapper around pre-sanitized HTML rendered exclusively via {@code Censor}
 * (Constitution Principle VI, ADR-010, D2).
 *
 * <p>Only {@code codex/fragments/richText.jte} renders {@link SanitizedHtml} unescaped.
 *
 * @param html censored and sanitized HTML fragment
 */
public record SanitizedHtml(String html) {

    public SanitizedHtml {
        html = html == null ? "" : html;
    }

    public boolean isEmpty() {
        return html.isBlank();
    }
}
