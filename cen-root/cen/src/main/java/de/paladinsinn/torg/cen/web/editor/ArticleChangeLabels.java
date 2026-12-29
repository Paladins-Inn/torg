/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.cen.application.port.in.ArticleHistoryQuery.Change;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.SourceNotice;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.persistence.history.web.ChangeLabels;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * The names and values of the changed fields of an article (ADR-066).
 *
 * @param t the texts of the page.
 */
record ArticleChangeLabels(MessageLocalizer t) implements ChangeLabels {
    private static final String SEPARATOR = "/";

    /**
     * @param change a changed value.
     * @return the path of its field, with the language of a variant.
     */
    static String path(final Change change) {
        return change.language() == null ? change.field().name() : change.field().name() + SEPARATOR + change.language();
    }

    @Override
    public String field(final String path) {
        String[] parts = path.split(SEPARATOR);
        String name = t.text("editor.history." + parts[0]);
        return parts.length == 1 ? name
                : t.text("editor.history.language", name, t.languageName(Locale.forLanguageTag(parts[1])));
    }

    @Override
    public Optional<String> value(final String path, final Object value) {
        return switch (value) {
            case ArticleState state -> Optional.of(t.text("editor.history.state." + state.name()));
            case SourceNotice notice -> Optional.of(t.text("editor.notice." + notice.name()));
            // the reference of the Markdown, which the editing page shows beside each image
            case UUID image -> Optional.of("image:" + image);
            default -> Optional.empty();
        };
    }
}
