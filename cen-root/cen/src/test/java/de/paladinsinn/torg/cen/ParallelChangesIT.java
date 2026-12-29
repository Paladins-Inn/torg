/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen;

import de.paladinsinn.torg.cen.application.port.in.ArticleEditorCommand;
import de.paladinsinn.torg.cen.application.port.in.ConcurrentArticleChangeException;
import de.paladinsinn.torg.cen.application.port.in.SeenArticle;
import de.paladinsinn.torg.cen.application.port.out.ArticlePersistencePort;
import de.paladinsinn.torg.cen.application.port.out.SourcePersistencePort;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.EditorCaller;
import de.paladinsinn.torg.cen.domain.SourceKind;
import java.util.UUID;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Two editors save the same article in overlapping transactions (ADR-065): exactly one of them wins, and
 * the other one gets a conflict.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ParallelChangesIT {
    private static final SeenArticle DRAFT = new SeenArticle(ArticleState.DRAFT, null);
    private static final EditorCaller EDITOR = new EditorCaller(null, false, Set.of(EditorNewsData.FACTION));

    @Autowired
    private ArticleEditorCommand editor;
    @Autowired
    private SourcePersistencePort sources;
    @Autowired
    private ArticlePersistencePort articles;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private PlatformTransactionManager transactions;

    @AfterEach
    void removeArticles() {
        EditorNewsData.remove(jdbc);
    }

    /** Saves a title; the answer is whether the change won. */
    private boolean save(final Article draft, final String title) {
        try {
            editor.saveVariant(EDITOR, draft.id(), DRAFT, new ArticleVariant("en", title, "SYN", "SYN"));
            return true;
        } catch (ConcurrentArticleChangeException | OptimisticLockingFailureException conflict) {
            return false;
        }
    }

    /** The row is locked until both transactions have read the article and wait with their change. */
    @Test
    void exactlyOneOfTwoParallelChangesWins() throws Exception {
        Article draft = new EditorNewsData(sources, articles).draft(SourceKind.MISSION, "SYN-ED Mission");
        boolean first;
        boolean second;
        try (ExecutorService editors = Executors.newFixedThreadPool(2)) {
            List<Future<Boolean>> results = new TransactionTemplate(transactions).execute(lock -> {
                jdbc.queryForList("SELECT id FROM cen_article WHERE id = ? FOR UPDATE", draft.id());
                List<Future<Boolean>> started = List.of(editors.submit(() -> save(draft, "SYN first")),
                        editors.submit(() -> save(draft, "SYN second")));
                Awaitility.await().atMost(Duration.ofSeconds(60)).until(() -> jdbc.queryForObject(
                        "SELECT count(*) FROM pg_stat_activity WHERE wait_event_type = 'Lock' AND query ILIKE ?",
                        Integer.class, "update%cen_article%") == 2);
                return started;
            });
            first = results.getFirst().get(60, TimeUnit.SECONDS);
            second = results.getLast().get(60, TimeUnit.SECONDS);
        }

        assertThat(first).isNotEqualTo(second);
        Article stored = articles.findById(draft.id()).orElseThrow();
        assertThat(stored.version()).isEqualTo(draft.version() + 1);
        assertThat(stored.variants().get("en").title()).isEqualTo(first ? "SYN first" : "SYN second");
    }
}
