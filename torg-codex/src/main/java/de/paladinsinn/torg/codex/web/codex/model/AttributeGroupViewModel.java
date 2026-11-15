/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex.model;

import java.util.List;

/**
 * View model for a titled card of key-value attributes/statistics on a single-element detail page.
 *
 * @param title card heading
 * @param items non-empty attribute rows
 */
public record AttributeGroupViewModel(String title, List<AttributeItem> items) {

    /**
     * Single labeled attribute value (either plain escaped text or pre-sanitized markup).
     *
     * @param label       field label
     * @param plainValue  plain text value when {@code markupValue == null}
     * @param markupValue censored and sanitized HTML when rendered as markup
     */
    public record AttributeItem(String label, String plainValue, SanitizedHtml markupValue) {
    }
}
