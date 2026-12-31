/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.cen.domain.ArticleField;
import de.paladinsinn.torg.cen.domain.ArticleLanguage;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * A translation of one field that an AI service proposed and that waits for the decision of the editor (ADR-071). The
 * page keeps it in a text area of the form, so it needs no state on the server.
 *
 * @param language the language code of the translation.
 * @param field    the field.
 * @param text     the translation, perhaps changed by the editor.
 */
record TranslationProposal(String language, ArticleField field, String text) {
    /** The start of the names of the text areas: {@code proposal-<language>-<field>}. */
    static final String PREFIX = "proposal-";
    /** The start of the names of the checkboxes that confirm a replacement. */
    static final String REPLACE = "replace-";

    // Normalises the line ends that a browser sends.
    TranslationProposal {
        text = Objects.toString(text, "").replace("\r\n", "\n");
    }

    /**
     * @return the name of the text area, for example {@code proposal-de-title}.
     */
    String name() {
        return PREFIX + key();
    }

    /**
     * @return the name of the checkbox that confirms the replacement of the existing text.
     */
    String replaceName() {
        return REPLACE + key();
    }

    /**
     * @return the language and the field, for example {@code de-title}; the value of the button that saves it.
     */
    String key() {
        return language + "-" + field.code();
    }

    /**
     * @param parameter the request parameters by name.
     * @return the proposals of the form, in the order of the languages and the fields.
     */
    static List<TranslationProposal> read(final Function<String, String> parameter) {
        List<TranslationProposal> proposals = new ArrayList<>();
        for (ArticleLanguage language : ArticleLanguage.values()) {
            for (ArticleField field : ArticleField.values()) {
                String text = parameter.apply(PREFIX + language.code() + "-" + field.code());
                if (text != null) {
                    proposals.add(new TranslationProposal(language.code(), field, text));
                }
            }
        }
        return proposals;
    }
}
