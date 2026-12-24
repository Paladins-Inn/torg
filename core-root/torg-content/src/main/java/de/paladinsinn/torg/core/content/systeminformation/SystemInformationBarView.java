/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation;

/**
 * What the bar shows (ADR-059): the sanitised HTML of the text and its language. The fragment
 * {@code torg/system-information/bar.jte} takes it.
 *
 * @param html     the rendered and sanitised Markdown text; safe to write unescaped.
 * @param language the language code of the text, for the attribute {@code lang}.
 */
public record SystemInformationBarView(String html, String language) {
}
