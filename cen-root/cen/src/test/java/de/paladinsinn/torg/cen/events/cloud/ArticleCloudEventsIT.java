/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.events.cloud;

import de.paladinsinn.torg.cen.EditorNewsData;
import de.paladinsinn.torg.cen.TestcontainersConfiguration;
import de.paladinsinn.torg.cen.application.port.in.ArticleDeletionCommand;
import de.paladinsinn.torg.cen.application.port.in.ArticleEditorCommand;
import de.paladinsinn.torg.cen.application.port.in.SeenArticle;
import de.paladinsinn.torg.cen.application.port.out.ArticlePersistencePort;
import de.paladinsinn.torg.cen.application.port.out.SourcePersistencePort;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleRuleException;
import de.paladinsinn.torg.cen.domain.EditorCaller;
import de.paladinsinn.torg.cen.domain.SourceKind;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The use cases of the editors send the events {@code cen.article.<event>} through {@code torg-events} after the
 * commit (ADR-003, ADR-065). Without the broker, the sender publishes them as local events, which the test records; a
 * refused change sends nothing.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@RecordApplicationEvents
class ArticleCloudEventsIT {
    private static final EditorCaller EDITOR = new EditorCaller(null, false, Set.of(EditorNewsData.FACTION));

    @Autowired
    private ArticleEditorCommand editor;
    @Autowired
    private ArticleDeletionCommand deletion;
    @Autowired
    private SourcePersistencePort sources;
    @Autowired
    private ArticlePersistencePort articles;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private ApplicationEvents events;

    @AfterEach
    void removeArticles() {
        EditorNewsData.remove(jdbc);
    }

    @Test
    void aReleasedArticleIsAnnouncedWithdrawnAndDeleted() {
        Article draft = new EditorNewsData(sources, articles).draft(SourceKind.MISSION, "SYN-ED Mission");

        Article released = editor.release(EDITOR, draft.id(), SeenArticle.of(draft));
        assertThatThrownBy(() -> editor.release(EDITOR, draft.id(), SeenArticle.of(released)))
                .isInstanceOf(ArticleRuleException.class);
        Article withdrawn = editor.withdraw(EDITOR, draft.id());
        deletion.delete(EDITOR, Map.of(draft.id(), SeenArticle.of(withdrawn)));

        assertThat(events.stream(ArticleReleasedV1.class)).singleElement().satisfies(event -> {
            assertThat(event.data().id()).isEqualTo(draft.id());
            assertThat(event.data().url()).isEqualTo("https://news.example.org/news/" + draft.id());
            assertThat(event.data().variants()).extracting(ArticleData.VariantData::text)
                    .containsExactly("SYN-ED text.");
        });
        ArticleKeyData key = new ArticleKeyData(draft.id(), withdrawn.version(), EditorNewsData.FACTION,
                SourceKind.MISSION, draft.source().id());
        assertThat(events.stream(ArticleWithdrawnV1.class)).containsExactly(new ArticleWithdrawnV1(key));
        assertThat(events.stream(ArticleDeletedV1.class)).containsExactly(new ArticleDeletedV1(key));
        assertThat(events.stream(ArticleUpdatedV1.class)).isEmpty();
    }
}
