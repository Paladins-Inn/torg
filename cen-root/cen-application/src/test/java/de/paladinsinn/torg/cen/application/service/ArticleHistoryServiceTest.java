/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import de.paladinsinn.torg.cen.application.port.in.ArticleHistoryQuery.Change;
import de.paladinsinn.torg.cen.application.port.in.ArticleHistoryQuery.Changes;
import de.paladinsinn.torg.cen.application.port.in.ArticleHistoryQuery.Field;
import de.paladinsinn.torg.cen.application.port.in.ArticleHistoryQuery.Kind;
import de.paladinsinn.torg.cen.application.port.in.ArticleHistoryQuery.Revision;
import de.paladinsinn.torg.cen.application.port.in.ArticleHistoryQuery.Revisions;
import de.paladinsinn.torg.cen.application.port.out.ArticleHistoryPort;
import de.paladinsinn.torg.cen.application.port.out.ArticleHistoryPort.Part;
import de.paladinsinn.torg.cen.application.port.out.ArticleHistoryPort.RecordedChange;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.EditorCaller;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceNotice;
import de.paladinsinn.torg.cen.domain.SourceRef;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Who sees the changes of an article, and what they show (ADR-065, ADR-066).
 */
class ArticleHistoryServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-29T08:00:00Z");
    private static final EditorCaller EDITOR = new EditorCaller(null, false, Set.of("synthetic-faction"));
    private static final EditorCaller FOREIGN = new EditorCaller(null, false, Set.of("other-faction"));
    private static final ArticleVariant EN = new ArticleVariant("en", "SYN title", "SYN teaser", "SYN text");
    private static final Set<Part> ALL = EnumSet.allOf(Part.class);

    private final InMemoryStores.Articles articles = new InMemoryStores.Articles();
    private final ArticleHistoryPort history = mock(ArticleHistoryPort.class);
    private final ArticleHistoryService service = new ArticleHistoryService(articles, history);
    private final Article article = articles.put(Article.draft(UUID.randomUUID(), "synthetic-faction",
            new SourceRef(SourceKind.MISSION, new UUID(0, 1)), EN, NOW));

    private Changes changes(final boolean known, final Set<Part> parts, final Article before, final Article after) {
        when(history.change(article.id(), 7)).thenReturn(Optional.of(new RecordedChange(known, parts, before, after)));
        return service.changes(EDITOR, article.id(), 7).orElseThrow();
    }

    @Test
    void onlyAnEditorOfTheFactionSeesTheRevisions() {
        Revisions page = new Revisions(List.of(new Revision(7, NOW, null, Kind.CREATED)), 1);
        when(history.revisions(article.id(), 2, 10)).thenReturn(page);

        assertThat(service.revisions(EDITOR, article.id(), 2, 10)).contains(page);
        assertThat(service.revisions(EDITOR, UUID.randomUUID(), 0, 10)).isEmpty();
        assertThat(service.revisions(FOREIGN, article.id(), 0, 10)).isEmpty();
        verify(history).revisions(any(), anyInt(), anyInt());
    }

    @Test
    void theChangedValuesNeedTheScopeForTheArticleAndForBothStates() {
        assertThat(service.changes(FOREIGN, article.id(), 7)).isEmpty();
        verifyNoInteractions(history);
        when(history.change(any(), anyLong())).thenReturn(Optional.empty());
        assertThat(service.changes(EDITOR, article.id(), 7)).as("no such revision").isEmpty();

        Article other = article.toBuilder().faction("other-faction").build();
        for (RecordedChange change : List.of(new RecordedChange(true, ALL, other, article),
                new RecordedChange(true, ALL, article, other), new RecordedChange(true, ALL, null, other))) {
            when(history.change(any(), anyLong())).thenReturn(Optional.of(change));
            assertThat(service.changes(EDITOR, article.id(), 7)).as("%s", change).isEmpty();
        }
    }

    @Test
    void aNewArticleShowsItsValues() {
        Changes created = changes(true, ALL, null, article);

        assertThat(created.previousKnown()).isTrue();
        assertThat(created.changes()).containsExactly(new Change(Field.STATE, null, null, ArticleState.DRAFT),
                new Change(Field.TITLE, "en", null, "SYN title"), new Change(Field.TEASER, "en", null, "SYN teaser"),
                new Change(Field.TEXT, "en", null, "SYN text"));
    }

    @Test
    void aChangeShowsOnlyTheMarkedPartsAndTheChangedTexts() {
        UUID image = new UUID(0, 8);
        Article after = article.toBuilder().state(ArticleState.RELEASED).released(NOW).withdrawn(NOW)
                .notice(SourceNotice.SOURCE_CHANGED).images(List.of(image)).titleImage(image).variants(Map.of(
                        "en", new ArticleVariant("en", "SYN new title", "SYN teaser", "SYN text", "SYN alt"),
                        "de", new ArticleVariant("de", "SYN Titel", "", ""))).build();

        assertThat(changes(true, ALL, article, after).changes()).containsExactly(
                new Change(Field.STATE, null, ArticleState.DRAFT, ArticleState.RELEASED),
                new Change(Field.NOTICE, null, null, SourceNotice.SOURCE_CHANGED),
                new Change(Field.RELEASED, null, null, NOW), new Change(Field.WITHDRAWN, null, null, NOW),
                new Change(Field.TITLE_IMAGE, null, null, image), new Change(Field.IMAGES, null, null, List.of(image)),
                new Change(Field.TITLE, "de", null, "SYN Titel"),
                new Change(Field.TITLE, "en", "SYN title", "SYN new title"),
                new Change(Field.TITLE_IMAGE_ALT, "en", null, "SYN alt"));
        assertThat(changes(true, Set.of(Part.NOTICE), article, after).changes()).extracting(Change::field)
                .as("a data load changed the rest").containsExactly(Field.NOTICE);
        assertThat(changes(false, Set.of(Part.STATE), article, null)).satisfies(removed -> {
            assertThat(removed.previousKnown()).isFalse();
            assertThat(removed.changes()).containsExactly(new Change(Field.STATE, null, ArticleState.DRAFT, null));
        });
        assertThat(changes(true, ALL, article, null).changes()).contains(new Change(Field.TEXT, "en", "SYN text", null));
    }
}
