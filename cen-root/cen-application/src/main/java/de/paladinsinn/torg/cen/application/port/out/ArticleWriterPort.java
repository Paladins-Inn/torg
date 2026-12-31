/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.out;

import de.paladinsinn.torg.cen.domain.ArticleField;

/**
 * Driven port: an AI service that writes and translates the texts of the articles (ADR-071). The adapter owns the
 * instructions; the use cases hand it data in which operatives appear only as placeholders {@code {{opN}}}. A result is a
 * proposal: the use cases check it before an editor sees it.
 */
public interface ArticleWriterPort {
    /**
     * @return whether the AI service is configured; without it, the editors see no AI function.
     */
    boolean isAvailable();

    /**
     * Writes an English article from the data of a source object.
     *
     * @param data the facts of the source object, with placeholders for the operatives.
     * @return the proposed title, teaser, and text.
     * @throws ArticleWriterException if the service gives no usable answer.
     */
    WrittenArticle formulate(String data);

    /**
     * Translates the text of one field.
     *
     * @param field the field of the text.
     * @param from  the language code of the text.
     * @param to    the language code of the translation.
     * @param text  the text, with placeholders for the operatives.
     * @return the translation.
     * @throws ArticleWriterException if the service gives no usable answer.
     */
    String translate(ArticleField field, String from, String to, String text);

    /**
     * A proposed article.
     *
     * @param title  the title, plain text.
     * @param teaser the teaser, Markdown.
     * @param text   the text, Markdown.
     */
    record WrittenArticle(String title, String teaser, String text) {
    }
}
