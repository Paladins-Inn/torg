/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.cen.application.port.in.SeenArticle;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.SourceNotice;

import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;

/**
 * An article of the question before a deletion as one value of the form (ADR-065): the id, the shown state, and the shown
 * notice, separated by colons. One value for each article keeps the form of the largest page below the limit of the server
 * for the number of request parameters.
 *
 * @param id   the id of the article.
 * @param seen what the page showed about it.
 */
record SelectedArticle(UUID id, SeenArticle seen) {
    private static final String SEPARATOR = ":";
    private static final int PARTS = 3;

    /**
     * @param value a value of the form.
     * @return the article; empty for a value that no page sends.
     */
    static Optional<SelectedArticle> read(final String value) {
        String[] parts = value.split(SEPARATOR, -1);
        if (parts.length != PARTS) {
            return Optional.empty();
        }
        return id(parts[0]).map(id -> new SelectedArticle(id, new SeenArticle(
                constant(ArticleState.values(), parts[1]), constant(SourceNotice.values(), parts[2]))));
    }

    /**
     * @param value the text of an id.
     * @return the id; empty for another text.
     */
    static Optional<UUID> id(final String value) {
        try {
            return Optional.of(UUID.fromString(value));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private static <E extends Enum<E>> E constant(final E[] values, final String name) {
        return Arrays.stream(values).filter(value -> value.name().equals(name)).findFirst().orElse(null);
    }

    /**
     * @return the value of the form.
     */
    String value() {
        return id + SEPARATOR + seen.state().name() + SEPARATOR + (seen.notice() == null ? "" : seen.notice().name());
    }
}
