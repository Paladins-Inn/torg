/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

/**
 * A teaser of the main page, shown as a tile (ADR-065), ready for the template: the teaser text is already sanitised HTML.
 *
 * @param href          the detail page of the article, with the faction of the page.
 * @param kind          the kind of the source in the language of the page, for example {@code Mission}.
 * @param language      the language tag of the shown variant; the attribute {@code lang} of the teaser.
 * @param otherLanguage the note in the language of the page that the variant is in another language, or {@code null}.
 * @param title         the headline.
 * @param html          the teaser rendered from Markdown and sanitised.
 * @param image         the title image with its alternative text and its framing, or {@code null} without one.
 * @param ced           the Core Earth Date (CED) in the language of the reader, or {@code null}.
 * @param cedIso        the CED as {@code yyyy-MM-dd} for the attribute {@code datetime}, or {@code null}.
 * @param date          the release date in the zone and language of the reader, or {@code null}.
 * @param dateIso       the release time as ISO 8601 in UTC for the attribute {@code datetime}, or {@code null}.
 * @param aiLabel       the AI label beside the headline, or {@code null} for a text without AI output or with a hidden
 *                      label (ADR-071).
 */
public record TeaserView(String href, String kind, String language, String otherLanguage, String title, String html,
                         TitleImageView image, String ced, String cedIso, String date, String dateIso,
                         NewsArticleView.AiLabel aiLabel) {
}
