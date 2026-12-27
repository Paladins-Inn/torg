/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

/**
 * An entry of the language bar of the banner (ADR-044): a link to the same page in another language, shown as a flag.
 *
 * @param tag     the language tag, for example {@code de}; the value of the attributes {@code lang} and
 *                {@code hreflang}.
 * @param label   the name of the language in the language itself, for example {@code Deutsch}; the text alternative
 *                of the flag.
 * @param href    the current page with the kept parameter {@code faction} and the parameter {@code lang}.
 * @param flagUrl the URL of the flag of the language; {@code null} if there is none, then the bar shows the name.
 * @param current whether the page is shown in this language.
 */
public record LanguageLink(String tag, String label, String href, String flagUrl, boolean current) {
}
