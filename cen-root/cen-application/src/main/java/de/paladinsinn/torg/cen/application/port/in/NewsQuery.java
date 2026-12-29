/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.in;

import de.paladinsinn.torg.cen.domain.SourceKind;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Driving port of the public pages (ADR-065). It returns only released articles and the names of the ticker; drafts,
 * notices, and the fields of the source copies never reach a reader.
 */
public interface NewsQuery {
    /**
     * @return the slugs of the factions, in the configured order.
     */
    List<String> factions();

    /**
     * @param faction  the slug of the faction of the page.
     * @param language the language of the reader.
     * @return the main page of the faction; empty for an unknown faction.
     */
    Optional<MainPageView> mainPage(String faction, String language);

    /**
     * Reads a page of the released articles of a kind, the latest release first. The decision points include the default
     * articles of {@code delphi-council}.
     *
     * @param faction  the slug of the faction of the page.
     * @param kind     the kind.
     * @param language the language of the reader.
     * @param page     the page, starting at 1; a page that does not exist becomes the nearest one.
     * @param size     the largest number of articles of a page, at least 1.
     * @return the articles of the page; empty for an unknown faction.
     */
    Optional<CategoryView> category(String faction, SourceKind kind, String language, int page, int size);

    /**
     * Reads the released articles of a kind whose Core Earth Date (CED) lies in a period, the earliest first.
     *
     * @param faction  the slug of the faction of the page.
     * @param kind     the kind.
     * @param language the language of the reader.
     * @param from     the first day of the period in the game world.
     * @param to       the day after the period.
     * @return the articles; empty for an unknown faction.
     */
    Optional<List<ArticleTeaser>> calendar(String faction, SourceKind kind, String language, LocalDate from,
                                           LocalDate to);

    /**
     * @return the current Core Earth Date of the campaign; the calendars show its month and mark its day.
     */
    LocalDate currentCed();

    /**
     * Reads a released article. A released article of {@code delphi-council} about a decision point MAY be read with
     * another faction that has no released article of its own about it.
     *
     * @param article  the id of the article.
     * @param faction  the faction of the page, or {@code null} for the faction of the article.
     * @param language the language of the reader.
     * @return the article; empty if missing, not released, or not readable with the faction.
     */
    Optional<ArticleDetailView> article(UUID article, String faction, String language);
}
