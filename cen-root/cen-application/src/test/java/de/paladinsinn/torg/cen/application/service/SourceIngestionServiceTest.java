/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import de.paladinsinn.torg.cen.application.port.in.SourceEventCommand.IngestionResult;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.FactionCatalogue;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceNotice;
import de.paladinsinn.torg.cen.domain.SourceObject;
import de.paladinsinn.torg.cen.domain.SourceRef;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Ingestion of the DCIS events into source copies and drafts (ADR-065): drafts per faction, the fan-out of decision
 * points, idempotency, updates of unedited drafts, and notices for edited and released articles.
 */
class SourceIngestionServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-27T12:00:00Z");
    private static final FactionCatalogue FACTIONS = new FactionCatalogue(
            List.of("delphi-council", "synthetic-faction", "other-faction"));

    private InMemoryStores.Sources sources;
    private InMemoryStores.Articles articles;
    private SourceIngestionService service;

    @BeforeEach
    void setUp() {
        sources = new InMemoryStores.Sources();
        articles = new InMemoryStores.Articles();
        service = new SourceIngestionService(sources, articles, new InMemoryStores.Templates(), FACTIONS,
                Clock.fixed(NOW, ZoneOffset.UTC), UUID::randomUUID);
    }

    private static SourceObject mission(final int version) {
        return SourceObject.builder().ref(new SourceRef(SourceKind.MISSION, new UUID(0, 1))).version(version)
                .name("SYN Mission").summary("SYN description v" + version)
                .factions(Set.of("synthetic-faction", "unknown-faction")).build();
    }

    @Test
    void theFirstEventCreatesTheSourceAndADraftForEachListedFaction() {
        assertThat(service.ingest(mission(1))).isEqualTo(IngestionResult.CREATED);

        assertThat(sources.records).hasSize(1);
        assertThat(sources.records.values().iterator().next().received()).isEqualTo(NOW);
        assertThat(articles.articles.values()).singleElement().satisfies(article -> {
            assertThat(article.faction()).isEqualTo("synthetic-faction");
            assertThat(article.state()).isEqualTo(ArticleState.DRAFT);
            assertThat(article.variantFor("en")).get().extracting(resolved -> resolved.variant().title())
                    .isEqualTo("SYN Mission");
        });
    }

    @Test
    void aDecisionPointCreatesADraftForEveryFaction() {
        SourceObject point = SourceObject.builder().ref(new SourceRef(SourceKind.DECISION_POINT, new UUID(0, 2)))
                .version(0).name("SYN Point").factions(Set.of("synthetic-faction")).build();

        service.ingest(point);

        assertThat(articles.articles.values()).extracting(Article::faction)
                .containsExactly("delphi-council", "synthetic-faction", "other-faction");
    }

    @Test
    void aDeletedObjectCreatesNoDraft() {
        assertThat(service.ingest(mission(1).toBuilder().deleted(NOW).build())).isEqualTo(IngestionResult.CREATED);

        assertThat(sources.records).hasSize(1);
        assertThat(articles.articles).isEmpty();
    }

    @Test
    void repeatedAndStaleEventsChangeNothing() {
        service.ingest(mission(2));
        Article draft = articles.articles.values().iterator().next();

        assertThat(service.ingest(mission(2))).isEqualTo(IngestionResult.DUPLICATE);
        assertThat(service.ingest(mission(1))).isEqualTo(IngestionResult.STALE);

        assertThat(articles.articles.values()).containsExactly(draft);
        assertThat(sources.records.values().iterator().next().source()).isEqualTo(mission(2));
    }

    @Test
    void aChangeRegeneratesUneditedDraftsAndNoticesTheOthers() {
        service.ingest(SourceObject.builder().ref(new SourceRef(SourceKind.DECISION_POINT, new UUID(0, 3)))
                .version(1).name("SYN Point").summary("SYN summary").build());
        List<Article> drafts = List.copyOf(articles.articles.values());
        articles.save(drafts.get(1).withVariant(new ArticleVariant("de", "SYN", "SYN", "SYN"), NOW));
        articles.save(drafts.get(2).release(NOW));

        assertThat(service.ingest(SourceObject.builder().ref(drafts.getFirst().source()).version(2)
                .name("SYN Point renamed").summary("SYN summary").build())).isEqualTo(IngestionResult.UPDATED);

        List<Article> after = List.copyOf(articles.articles.values());
        assertThat(after.get(0).notice()).isNull();
        assertThat(after.get(0).variantFor("en")).get().extracting(resolved -> resolved.variant().title())
                .isEqualTo("SYN Point renamed");
        assertThat(after.get(1).notice()).isEqualTo(SourceNotice.SOURCE_CHANGED);
        assertThat(after.get(1).variantFor("en")).get().extracting(resolved -> resolved.variant().title())
                .isEqualTo("SYN Point");
        assertThat(after.get(2).notice()).isEqualTo(SourceNotice.SOURCE_CHANGED);
        assertThat(after.get(2).state()).isEqualTo(ArticleState.RELEASED);
    }

    @Test
    void aDeletionNoticesEveryArticleAndWithdrawsNothing() {
        service.ingest(mission(1));
        Article draft = articles.articles.values().iterator().next();
        articles.save(draft.release(NOW));

        assertThat(service.ingest(mission(2).toBuilder().deleted(NOW).build())).isEqualTo(IngestionResult.UPDATED);

        assertThat(articles.articles.values()).singleElement().satisfies(article -> {
            assertThat(article.notice()).isEqualTo(SourceNotice.SOURCE_DELETED);
            assertThat(article.state()).isEqualTo(ArticleState.RELEASED);
        });
    }

    private static SourceObject operative(final int version) {
        return SourceObject.builder().ref(new SourceRef(SourceKind.OPERATIVE, new UUID(0, 4))).version(version)
                .name("SYN Hero").summary("SYN brave").imageUrl("https://dcis.example.org/images/portrait")
                .factions(Set.of("synthetic-faction")).build();
    }

    private static SourceObject pseudonymised(final int version) {
        return operative(version).toBuilder().name("pseudonym-00000000000000000000000000000004").summary(null)
                .imageUrl(null).pseudonymized(true).deleted(NOW).build();
    }

    private Article only() {
        return articles.articles.values().iterator().next();
    }

    @Test
    void aPseudonymisationRegeneratesAnUneditedDraftAlsoOfARetiredOperative() {
        service.ingest(operative(1));
        service.ingest(operative(2).toBuilder().deleted(NOW).build());
        assertThat(only().sortedVariants()).containsExactly(new ArticleVariant("en", "SYN Hero", "SYN brave", "SYN brave"));

        assertThat(service.ingest(pseudonymised(3))).isEqualTo(IngestionResult.UPDATED);

        assertThat(only().isUneditedDraft()).isTrue();
        assertThat(only().sortedVariants()).containsExactly(
                new ArticleVariant("en", "pseudonym-00000000000000000000000000000004", "", ""));
        assertThat(only().notice()).isEqualTo(SourceNotice.SOURCE_PSEUDONYMIZED);
        assertThat(sources.records.values()).singleElement().satisfies(record ->
                assertThat(record.source()).isEqualTo(pseudonymised(3)));
    }

    @Test
    void aPseudonymisationKeepsAnEditedArticleAndNoticesItOnce() {
        service.ingest(operative(1));
        ArticleVariant edited = new ArticleVariant("en", "SYN Hero wins", "SYN", "SYN");
        articles.save(only().withVariant(edited, NOW));

        service.ingest(pseudonymised(2));
        assertThat(only().sortedVariants()).containsExactly(edited);
        assertThat(only().state()).isEqualTo(ArticleState.IN_EDIT);
        assertThat(only().notice()).isEqualTo(SourceNotice.SOURCE_PSEUDONYMIZED);

        // the reactivation does not hide the notice, and after the acknowledgement it does not return
        service.ingest(pseudonymised(3).toBuilder().deleted(null).build());
        assertThat(only().notice()).isEqualTo(SourceNotice.SOURCE_PSEUDONYMIZED);
        articles.save(only().acknowledgeNotice(NOW));
        service.ingest(pseudonymised(4).toBuilder().deleted(null).xp(5).build());
        assertThat(only().notice()).isEqualTo(SourceNotice.SOURCE_CHANGED);
    }

    /** The operative under its pseudonym after a take-over: a new owner wrote a description. */
    private static SourceObject takenOver(final int version) {
        return pseudonymised(version).toBuilder().deleted(null).pseudonymized(false).summary("SYN second person")
                .imageUrl("https://dcis.example.org/images/second").build();
    }

    @Test
    void aSecondPseudonymisationCleansTheDraftAgainAndTheSameEventChangesNothing() {
        service.ingest(operative(1));
        service.ingest(pseudonymised(2));
        service.ingest(takenOver(3));
        assertThat(only().sortedVariants().getFirst().text()).isEqualTo("SYN second person");
        assertThat(only().notice()).isNull();

        service.ingest(pseudonymised(4));

        Article cleaned = only();
        assertThat(cleaned.sortedVariants().getFirst().text()).isEmpty();
        assertThat(cleaned.notice()).isEqualTo(SourceNotice.SOURCE_PSEUDONYMIZED);
        assertThat(service.ingest(pseudonymised(4))).isEqualTo(IngestionResult.DUPLICATE);
        assertThat(only()).isEqualTo(cleaned);
    }

    @Test
    void aSecondPseudonymisationNoticesAnEditedArticleAgain() {
        service.ingest(operative(1));
        service.ingest(pseudonymised(2));
        service.ingest(takenOver(3));
        ArticleVariant edited = new ArticleVariant("en", "SYN", "SYN", "SYN second person wins");
        articles.save(only().withVariant(edited, NOW));

        service.ingest(pseudonymised(4));

        assertThat(only().sortedVariants()).containsExactly(edited);
        assertThat(only().notice()).isEqualTo(SourceNotice.SOURCE_PSEUDONYMIZED);
    }

    /** The article quotes a description that the player emptied before the deletion. */
    @Test
    void aPseudonymisationNoticesAnArticleAlsoIfTheLastCopyHeldNoDataAnyMore() {
        service.ingest(takenOver(1));
        articles.save(only().release(NOW));
        SourceObject emptied = takenOver(2).toBuilder().summary(null).imageUrl(null).deleted(NOW).build();
        service.ingest(emptied);
        assertThat(only().notice()).isEqualTo(SourceNotice.SOURCE_DELETED);
        articles.save(only().acknowledgeNotice(NOW));

        service.ingest(emptied.toBuilder().version(3).pseudonymized(true).build());

        assertThat(only().sortedVariants().getFirst().text()).isEqualTo("SYN second person");
        assertThat(only().notice()).isEqualTo(SourceNotice.SOURCE_PSEUDONYMIZED);
    }

    @Test
    void anAcknowledgedNoticeComesBackOnlyWithANewPseudonymisation() {
        service.ingest(operative(1));
        articles.save(only().release(NOW));
        service.ingest(pseudonymised(2));
        articles.save(only().acknowledgeNotice(NOW));

        assertThat(service.ingest(pseudonymised(2))).isEqualTo(IngestionResult.DUPLICATE);
        assertThat(only().notice()).isNull();
        service.ingest(pseudonymised(3));
        assertThat(only().notice()).isEqualTo(SourceNotice.SOURCE_DELETED);

        service.ingest(pseudonymised(4).toBuilder().deleted(null).build());
        service.ingest(pseudonymised(5));
        assertThat(only().notice()).isEqualTo(SourceNotice.SOURCE_PSEUDONYMIZED);
    }

    @Test
    void aNormalOperativeWithTheNameOfAPseudonymKeepsItsTextWhenItRetires() {
        service.ingest(takenOver(1));
        Article draft = only();

        service.ingest(takenOver(2).toBuilder().deleted(NOW).build());

        assertThat(only().variants()).isEqualTo(draft.variants());
        assertThat(only().notice()).isEqualTo(SourceNotice.SOURCE_DELETED);
    }
}
