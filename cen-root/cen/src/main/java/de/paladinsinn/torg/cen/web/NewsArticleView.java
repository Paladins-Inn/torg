/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

/**
 * A released article for the detail page (ADR-065), ready for the template: teaser and text are already sanitised HTML.
 *
 * @param title       the headline.
 * @param kind        the kind of the source in the language of the page.
 * @param language    the language tag of the shown variant; the attribute {@code lang} of the article.
 * @param notice      the note that the article is shown in another language than the one of the reader, or
 *                    {@code null}.
 * @param image       the title image with its alternative text and its framing, or {@code null} without one.
 * @param teaserHtml  the teaser rendered from Markdown and sanitised.
 * @param textHtml    the text rendered from Markdown and sanitised, with the images of the article.
 * @param ced         the Core Earth Date (CED) in the language of the reader, or {@code null}.
 * @param cedIso      the CED as {@code yyyy-MM-dd} for the attribute {@code datetime}, or {@code null}.
 * @param date        the release date in the zone and language of the reader, or {@code null}.
 * @param dateIso     the release time as ISO 8601 in UTC for the attribute {@code datetime}, or {@code null}.
 * @param homeHref    the main page of the faction of the page.
 * @param editHref    the editing page for an editor of the faction of the article, or {@code null} for everybody else.
 * @param aiLabel     the AI label, or {@code null} for a text without AI output or with a hidden label (ADR-071).
 * @param authors     the names of the authors, joined for the page, or {@code null} without authors (ADR-071).
 */
public record NewsArticleView(String title, String kind, String language, String notice, TitleImageView image,
                              String teaserHtml, String textHtml, String ced, String cedIso, String date,
                              String dateIso, String homeHref, String editHref, AiLabel aiLabel, String authors) {
    /**
     * The basic EU icon of AI-generated content (ADR-071), shipped unchanged.
     *
     * @param src the address of the icon.
     * @param alt the alternative text in the language of the page.
     */
    public record AiLabel(String src, String alt) {
    }
}
