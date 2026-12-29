/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.data;

import de.paladinsinn.torg.cen.application.port.in.ArticleHistoryQuery.Kind;
import de.paladinsinn.torg.cen.application.port.in.ArticleHistoryQuery.Revision;
import de.paladinsinn.torg.cen.application.port.out.ArticleHistoryPort;
import de.paladinsinn.torg.cen.application.port.out.ArticleHistoryPort.Part;
import de.paladinsinn.torg.cen.application.port.out.ArticleHistoryPort.RecordedChange;
import de.paladinsinn.torg.cen.application.port.out.ArticlePersistencePort;
import de.paladinsinn.torg.cen.application.port.out.SourcePersistencePort;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceObject;
import de.paladinsinn.torg.cen.domain.SourceRecord;
import de.paladinsinn.torg.cen.domain.SourceRef;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The change log of the articles on PostgreSQL (ADR-066): the states before and after each change with all language variants
 * and images, and the erasure of the former states, which reaches the rows of its own transaction too.
 */
@SpringBootTest(classes = {CenDataTestApplication.class, CenPersistenceIT.Containers.class})
@ActiveProfiles("test")
class ArticleHistoryIT {
    private static final Instant NOW = Instant.parse("2026-12-29T08:00:00Z");
    private static final SourceRef MISSION = new SourceRef(SourceKind.MISSION, new UUID(0, 0xa1));
    private static final SourceRef HERO = new SourceRef(SourceKind.OPERATIVE, new UUID(0, 0xa2));
    private static final List<String> TABLES = List.of("cen_article_aud", "cen_article_variant_aud",
            "cen_article_image_aud");

    @Autowired
    private ArticleHistoryPort history;
    @Autowired
    private ArticlePersistencePort articles;
    @Autowired
    private SourcePersistencePort sources;
    @Autowired
    private TransactionTemplate transactions;
    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void cleanUp() {
        jdbc.update("DELETE FROM cen_article");
        jdbc.update("DELETE FROM cen_source");
        TABLES.forEach(table -> jdbc.update("DELETE FROM " + table));
        for (SourceRef ref : List.of(MISSION, HERO)) {
            sources.save(new SourceRecord(SourceObject.builder().ref(ref).version(1).build(), NOW));
        }
    }

    private static ArticleVariant variant(final String language, final String text) {
        return new ArticleVariant(language, "SYN title", "SYN teaser", text);
    }

    private Article create(final SourceRef source) {
        return articles.save(Article.draft(UUID.randomUUID(), "synthetic-faction", source, variant("en", "SYN one"), NOW));
    }

    private RecordedChange latest(final Article article) {
        long revision = history.revisions(article.id(), 0, 1).content().getFirst().revision();
        return history.change(article.id(), revision).orElseThrow();
    }

    private List<Integer> rows() {
        return TABLES.stream().map(table -> jdbc.queryForObject("SELECT count(*) FROM " + table, Integer.class)).toList();
    }

    @Test
    void everyChangeKnowsTheWholeArticleBeforeAndAfter() {
        UUID first = new UUID(0, 1);
        UUID second = new UUID(0, 2);
        Article created = create(MISSION);
        assertThat(latest(created)).satisfies(change -> {
            assertThat(change.before()).isNull();
            assertThat(change.after().variants()).isEqualTo(created.variants());
            assertThat(change.previousKnown()).isTrue();
        });

        Article translated = articles.save(created.withVariant(variant("de", "SYN zwei"), NOW)
                .withVariant(variant("fr", "SYN deux"), NOW).attachImage(first, NOW).attachImage(second, NOW));
        Article changed = articles.save(translated.withVariant(variant("de", "SYN drei"), NOW).detachImage(first, NOW)
                .withTitleImage(second, NOW));
        assertThat(latest(changed)).satisfies(change -> {
            assertThat(change.parts()).containsExactlyInAnyOrder(Part.VARIANTS, Part.IMAGES, Part.TITLE_IMAGE);
            assertThat(change.before().variants()).isEqualTo(translated.variants());
            assertThat(change.after().variants()).isEqualTo(changed.variants());
            assertThat(change.before().images()).containsExactly(first, second);
            assertThat(change.after().images()).containsExactly(second);
        });

        Article fewer = articles.save(changed.withoutVariant("fr", NOW));
        assertThat(latest(fewer).after().variants()).containsOnlyKeys("en", "de");
        Article released = articles.save(fewer.release(NOW));
        assertThat(latest(released)).satisfies(change -> {
            assertThat(change.parts()).containsExactlyInAnyOrder(Part.STATE, Part.RELEASED);
            assertThat(change.before().state()).isEqualTo(ArticleState.IN_EDIT);
            assertThat(change.after().variants()).isEqualTo(fewer.variants());
        });

        assertThat(history.revisions(created.id(), 0, 2)).satisfies(page -> {
            assertThat(page.total()).isEqualTo(5);
            assertThat(page.content()).hasSize(2).extracting(Revision::kind).containsOnly(Kind.CHANGED);
        });
        assertThat(history.revisions(created.id(), 4, 1).content()).singleElement().satisfies(revision -> {
            assertThat(revision.kind()).isEqualTo(Kind.CREATED);
            assertThat(revision.actor()).isNull();
        });
        assertThat(history.change(created.id(), Long.MAX_VALUE)).isEmpty();
    }

    private void pseudonymise() {
        sources.save(new SourceRecord(SourceObject.builder().ref(HERO).version(2).pseudonymized(true).deleted(NOW).build(),
                NOW));
    }

    /** Every save counts, whoever calls it: the state before or the state after names the operative. */
    @Test
    void aSaveLeavesNoFormerTextOfAnArticleThatNamesAPseudonymisedOperative() {
        Article linking = articles.save(create(MISSION).withLinkedOperatives(Set.of(HERO)));
        pseudonymise();

        Article cleaned = articles.save(linking.withVariant(variant("en", "SYN without a name"), NOW)
                .withLinkedOperatives(Set.of()));
        assertThat(rows()).as("the state before named the operative").containsExactly(0, 0, 0);

        Article next = articles.save(cleaned.withVariant(variant("en", "SYN next"), NOW));
        assertThat(latest(next)).satisfies(change -> {
            assertThat(change.previousKnown()).isFalse();
            assertThat(change.after().variants()).isEqualTo(next.variants());
        });

        articles.save(next.withLinkedOperatives(Set.of(HERO)).attachImage(new UUID(0, 1), NOW));
        assertThat(rows()).as("the state after names the operative").containsExactly(0, 0, 0);
        create(HERO);
        assertThat(rows()).as("a new article about the operative").containsExactly(0, 0, 0);
    }

    @Test
    void aPseudonymisationErasesEveryArticleThatEverNamedTheOperative() {
        Article about = create(HERO);
        articles.delete(about.id(), about.version());
        Article linking = create(MISSION);
        Article linked = articles.save(linking.withLinkedOperatives(Set.of(HERO)).attachImage(new UUID(0, 1), NOW));
        articles.save(linked.withLinkedOperatives(Set.of()));
        sources.save(new SourceRecord(SourceObject.builder().ref(new SourceRef(SourceKind.REPORT, HERO.id())).version(1)
                .build(), NOW));
        create(new SourceRef(SourceKind.REPORT, HERO.id()));

        transactions.executeWithoutResult(status -> articles.forgetNaming(HERO));

        assertThat(rows()).as("only the report with the same id").containsExactly(1, 1, 0);
    }
}
