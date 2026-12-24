/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation.web;

/**
 * The rendered text of a message in one language for the detail view (ADR-059).
 *
 * @param language the language code.
 * @param label    the name of the language in that language.
 * @param html     the rendered and sanitised Markdown; safe to write unescaped.
 */
public record SystemInformationTextBlock(String language, String label, String html) {
}
