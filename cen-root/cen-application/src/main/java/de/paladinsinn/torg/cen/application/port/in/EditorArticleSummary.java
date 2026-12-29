/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.in;

import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceNotice;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * An article in the list of an editor (ADR-065).
 *
 * @param id       the id of the article.
 * @param version  the version for the next command.
 * @param faction  the faction of the article.
 * @param kind     the kind of the source object.
 * @param sourceId the DCIS id of the source object.
 * @param title    the title of the {@code en} variant, else of the first variant.
 * @param state    the state.
 * @param edited   whether an editor changed the article.
 * @param notice   the notice about the source object, or {@code null}.
 * @param modified the time of the last change.
 * @param ced      the Core Earth Date (CED) of the happening, or {@code null}.
 * @param happened the real time of the happening, or {@code null}.
 * @param expires  the time when the unedited draft expires; {@code null} for every article that never expires.
 * @param languages the languages of the variants, sorted.
 */
public record EditorArticleSummary(UUID id, int version, String faction, SourceKind kind, UUID sourceId, String title,
                                   ArticleState state, boolean edited, SourceNotice notice, Instant modified,
                                   LocalDate ced, Instant happened, Instant expires, List<String> languages) {
    /**
     * Copies the languages.
     */
    public EditorArticleSummary {
        languages = List.copyOf(languages);
    }
}
