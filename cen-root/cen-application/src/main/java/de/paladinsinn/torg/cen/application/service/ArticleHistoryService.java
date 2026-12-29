/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import de.paladinsinn.torg.cen.application.port.in.ArticleHistoryQuery;
import de.paladinsinn.torg.cen.application.port.out.ArticleHistoryPort;
import de.paladinsinn.torg.cen.application.port.out.ArticleHistoryPort.Part;
import de.paladinsinn.torg.cen.application.port.out.ArticleHistoryPort.RecordedChange;
import de.paladinsinn.torg.cen.application.port.out.ArticlePersistencePort;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.EditorCaller;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Shows the editors of a faction what a change did to an article (ADR-065, ADR-066). The present article and both compared
 * states must belong to a faction that the editor edits; otherwise the answer is that of a missing article.
 */
public class ArticleHistoryService implements ArticleHistoryQuery {
    private final ArticlePersistencePort articles;
    private final ArticleHistoryPort history;

    /**
     * @param articles the articles.
     * @param history  the change log of the articles.
     */
    public ArticleHistoryService(final ArticlePersistencePort articles, final ArticleHistoryPort history) {
        this.articles = Objects.requireNonNull(articles, "articles");
        this.history = Objects.requireNonNull(history, "history");
    }

    @Override
    public Optional<Revisions> revisions(final EditorCaller caller, final UUID article, final int page, final int size) {
        return visible(caller, article).map(found -> history.revisions(article, page, size));
    }

    @Override
    public Optional<Changes> changes(final EditorCaller caller, final UUID article, final long revision) {
        return visible(caller, article).flatMap(found -> history.change(article, revision))
                .filter(change -> Stream.of(change.before(), change.after()).filter(Objects::nonNull)
                        .allMatch(state -> caller.mayEdit(state.faction())))
                .map(change -> new Changes(change.previousKnown(), changes(change)));
    }

    private Optional<Article> visible(final EditorCaller caller, final UUID article) {
        return articles.findById(article).filter(found -> caller.mayEdit(found.faction()));
    }

    private static List<Change> changes(final RecordedChange change) {
        List<Change> changes = new ArrayList<>();
        add(changes, change, Part.STATE, Field.STATE, Article::state);
        add(changes, change, Part.NOTICE, Field.NOTICE, Article::notice);
        add(changes, change, Part.RELEASED, Field.RELEASED, Article::released);
        add(changes, change, Part.WITHDRAWN, Field.WITHDRAWN, Article::withdrawn);
        add(changes, change, Part.TITLE_IMAGE, Field.TITLE_IMAGE, Article::titleImage);
        add(changes, change, Part.IMAGES, Field.IMAGES, article -> article.images().isEmpty() ? null : article.images());
        if (change.parts().contains(Part.VARIANTS)) {
            Map<String, ArticleVariant> before = variants(change.before());
            Map<String, ArticleVariant> after = variants(change.after());
            TreeSet<String> languages = new TreeSet<>(before.keySet());
            languages.addAll(after.keySet());
            for (String language : languages) {
                text(changes, Field.TITLE, language, before, after, ArticleVariant::title);
                text(changes, Field.TEASER, language, before, after, ArticleVariant::teaser);
                text(changes, Field.TEXT, language, before, after, ArticleVariant::text);
                text(changes, Field.TITLE_IMAGE_ALT, language, before, after, ArticleVariant::titleImageAlt);
            }
        }
        return changes;
    }

    /** The change log marks the changed part, so a data load between two changes never counts as the work of the editor. */
    private static void add(final List<Change> changes, final RecordedChange change, final Part part, final Field field,
                            final Function<Article, Object> value) {
        Object before = change.before() == null ? null : value.apply(change.before());
        Object after = change.after() == null ? null : value.apply(change.after());
        if (change.parts().contains(part) && (before != null || after != null)) {
            changes.add(new Change(field, null, before, after));
        }
    }

    /** The change log marks the variants as a whole, so only their comparison tells the changed texts. */
    private static void text(final List<Change> changes, final Field field, final String language,
                             final Map<String, ArticleVariant> before, final Map<String, ArticleVariant> after,
                             final Function<ArticleVariant, String> value) {
        String old = value(before.get(language), value);
        String next = value(after.get(language), value);
        if (!Objects.equals(old, next)) {
            changes.add(new Change(field, language, old, next));
        }
    }

    private static String value(final ArticleVariant variant, final Function<ArticleVariant, String> value) {
        return variant == null || value.apply(variant).isEmpty() ? null : value.apply(variant);
    }

    private static Map<String, ArticleVariant> variants(final Article article) {
        return article == null ? Map.of() : article.variants();
    }
}
