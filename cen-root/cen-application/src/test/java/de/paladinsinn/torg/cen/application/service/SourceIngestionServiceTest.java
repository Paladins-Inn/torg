/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import java.time.LocalDate;
import de.paladinsinn.torg.cen.domain.Campaign;
import de.paladinsinn.torg.cen.application.port.in.SourceEventCommand.IngestionResult;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.FactionCatalogue;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceNotice;
import de.paladinsinn.torg.cen.domain.SourceObject;
import de.paladinsinn.torg.cen.domain.SourceRecord;
import de.paladinsinn.torg.cen.domain.SourceRef;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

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
    private InMemoryStores.Campaigns campaigns;
    private SourceIngestionService service;

    @BeforeEach
    void setUp() {
        sources = new InMemoryStores.Sources();
        articles = new InMemoryStores.Articles();
        campaigns = new InMemoryStores.Campaigns();
        service = new SourceIngestionService(sources, articles, campaigns, new InMemoryStores.Templates(), FACTIONS,
                Clock.fixed(NOW, ZoneOffset.UTC), UUID::randomUUID, InMemoryStores.LINKS, event -> { });
    }

    private static SourceObject mission(final int version) {
        return SourceObject.builder().ref(new SourceRef(SourceKind.MISSION, new UUID(0, 1))).version(version)
                .name("SYN Mission").summary("SYN description v" + version)
                .ced(LocalDate.of(2018, 3, 5)).factions(Set.of("synthetic-faction", "unknown-faction")).build();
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
                .newsConsent(true).ced(Campaign.START).cedAssigned(true).factions(Set.of("synthetic-faction")).build();
    }

    private static SourceObject pseudonymised(final int version) {
        return operative(version).toBuilder().name("pseudonym-00000000000000000000000000000004").summary(null)
                .imageUrl(null).pseudonymized(true).newsConsent(false).deleted(NOW).build();
    }

    private Article only() {
        return articles.articles.values().iterator().next();
    }

    @Test
    void aPseudonymisationDeletesAnUneditedDraftAlsoOfARetiredOperative() {
        service.ingest(operative(1));
        service.ingest(operative(2).toBuilder().deleted(NOW).build());
        assertThat(only().sortedVariants()).containsExactly(
                new ArticleVariant("en", "SYN Hero", "SYN brave", "SYN brave"));

        assertThat(service.ingest(pseudonymised(3))).isEqualTo(IngestionResult.UPDATED);

        assertThat(articles.articles).isEmpty();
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
        assertThat(only().notice()).as("without a consent, CEN learns no change").isNull();
    }

    /** The operative under its pseudonym after a take-over: a new owner wrote a description. */
    private static SourceObject takenOver(final int version) {
        return pseudonymised(version).toBuilder().name("pseudonym-00000000000000000000000000000004")
                .deleted(null).pseudonymized(false).newsConsent(true).summary("SYN second person")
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

        assertThat(articles.articles).isEmpty();
        assertThat(service.ingest(pseudonymised(4))).isEqualTo(IngestionResult.DUPLICATE);
        assertThat(articles.articles).isEmpty();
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
        assertThat(only().notice()).as("nothing happened to the operative").isNull();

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

    private static Article linking(final SourceKind kind, final long id, final ArticleState state,
                                   final SourceRef... operatives) {
        StringBuilder text = new StringBuilder("SYN text");
        for (SourceRef operative : operatives) {
            text.append(" [x](https://dcis.example.org/operative/").append(operative.id()).append(")");
        }
        return Article.builder().id(UUID.randomUUID()).faction("other-faction").edited(true).state(state)
                .source(new SourceRef(kind, new UUID(1, id)))
                .variants(java.util.Map.of("en", new ArticleVariant("en", "SYN", "SYN", text.toString())))
                .linkedOperatives(Set.of(operatives)).modified(NOW).build();
    }

    /** Operative consent: "An operative without a consent makes no news" and "gets a draft". */
    @Test
    void onlyAnOperativeWithAConsentMakesNews() {
        assertThat(service.ingest(operative(1).toBuilder().newsConsent(null).build())).isEqualTo(IngestionResult.CREATED);
        assertThat(articles.articles).isEmpty();
        assertThat(sources.records.values().iterator().next().source().name()).isNull();
        service.ingest(operative(2).toBuilder().newsConsent(false).xp(7).build());
        assertThat(articles.articles).isEmpty();

        service.ingest(operative(3));
        assertThat(only().faction()).isEqualTo("synthetic-faction");
        assertThat(only().sortedVariants().getFirst().title()).isEqualTo("SYN Hero");
        assertThat(sources.records.values().iterator().next().source().summary()).isEqualTo("SYN brave");
    }

    /** "The end of the consent in every state" and "A repeated or an outdated event changes nothing". */
    @Test
    void theEndOfAConsentDeletesTheDraftAndNoticesTheOtherArticles() {
        SourceObject ended = operative(5).toBuilder().newsConsent(false).build();
        service.ingest(operative(1));
        service.ingest(ended);
        assertThat(articles.articles).as("the unedited draft is deleted").isEmpty();
        assertThat(service.ingest(operative(4))).as("an outdated event").isEqualTo(IngestionResult.STALE);
        assertThat(service.ingest(ended)).isEqualTo(IngestionResult.DUPLICATE);
        assertThat(articles.articles).isEmpty();

        service.ingest(operative(6));
        for (ArticleState state : List.of(ArticleState.IN_EDIT, ArticleState.RELEASED, ArticleState.WITHDRAWN)) {
            articles.articles.replaceAll((id, article) -> article.toBuilder().edited(true).state(state).notice(null)
                    .build());
            sources.save(new de.paladinsinn.torg.cen.domain.SourceRecord(operative(6), NOW));
            service.ingest(operative(7).toBuilder().newsConsent(false).build());
            assertThat(only().state()).isEqualTo(state);
            assertThat(only().sortedVariants().getFirst().title()).isEqualTo("SYN Hero");
            assertThat(only().notice()).isEqualTo(SourceNotice.SOURCE_CONSENT_ENDED);
        }
        articles.save(only().acknowledgeNotice(NOW));
        service.ingest(operative(8).toBuilder().newsConsent(false).build());
        assertThat(only().notice()).as("no second notice").isNull();
        service.ingest(operative(9).toBuilder().newsConsent(false).deleted(NOW).build());
        assertThat(only().notice()).as("retired").isEqualTo(SourceNotice.SOURCE_DELETED);
    }

    /** "The end of the consent in articles about other objects" and "Consenting again after a withdrawal". */
    @Test
    void articlesThatLinkToTheOperativeGetTheNoticeUntilEveryLinkHasAConsent() {
        SourceRef second = new SourceRef(SourceKind.OPERATIVE, new UUID(0, 5));
        service.ingest(operative(1));
        Article mission = articles.put(linking(SourceKind.MISSION, 1, ArticleState.IN_EDIT, operative(1).ref()));
        Article report = articles.put(linking(SourceKind.REPORT, 2, ArticleState.RELEASED, operative(1).ref(), second));
        Article other = articles.put(linking(SourceKind.MISSION, 3, ArticleState.WITHDRAWN));

        service.ingest(operative(2).toBuilder().newsConsent(false).build());
        assertThat(articles.articles.get(mission.id()).notice()).isEqualTo(SourceNotice.SOURCE_CONSENT_ENDED);
        assertThat(articles.articles.get(report.id()).notice()).isEqualTo(SourceNotice.SOURCE_CONSENT_ENDED);
        assertThat(articles.articles.get(report.id()).state()).isEqualTo(ArticleState.RELEASED);
        assertThat(articles.articles.get(other.id())).isEqualTo(other);

        service.ingest(operative(3));
        assertThat(articles.articles.get(mission.id()).notice()).as("other changes may have been hidden")
                .isEqualTo(SourceNotice.SOURCE_CHANGED);
        assertThat(articles.articles.get(report.id()).notice()).as("the other link has no consent")
                .isEqualTo(SourceNotice.SOURCE_CONSENT_ENDED);
        assertThat(articles.findBySource(operative(3).ref())).as("a new draft").singleElement()
                .satisfies(article -> assertThat(article.isUneditedDraft()).isTrue());
    }

    @Test
    void aNewConsentKeepsTheArticleAndCreatesNoSecondOne() {
        service.ingest(operative(1));
        articles.save(only().withVariant(new ArticleVariant("en", "SYN own", "SYN", "SYN"), NOW));
        service.ingest(operative(2).toBuilder().newsConsent(false).build());
        service.ingest(operative(3));
        assertThat(articles.articles.values()).singleElement().satisfies(article -> {
            assertThat(article.notice()).isEqualTo(SourceNotice.SOURCE_CHANGED);
            assertThat(article.state()).isEqualTo(ArticleState.IN_EDIT);
            assertThat(article.sortedVariants().getFirst().title()).isEqualTo("SYN own");
        });
        service.ingest(operative(4).toBuilder().newsConsent(false).build());
        articles.articles.clear();
        service.ingest(operative(5).toBuilder().deleted(NOW).build());
        assertThat(articles.articles).as("a retired operative gets no draft").isEmpty();
    }

    /** "The end of the consent meets an editor who saves the draft": the event is handed over again. */
    @Test
    void aDraftThatAnEditorChangesAtTheSameMomentIsNotDeleted() {
        InMemoryStores.Articles racing = new InMemoryStores.Articles() {
            @Override
            public boolean delete(final UUID id, final int version) {
                return false;
            }
        };
        service = new SourceIngestionService(sources, racing, campaigns, new InMemoryStores.Templates(), FACTIONS,
                Clock.fixed(NOW, ZoneOffset.UTC), UUID::randomUUID, InMemoryStores.LINKS, event -> { });
        service.ingest(operative(1));
        SourceObject ended = operative(2).toBuilder().newsConsent(false).build();
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> service.ingest(ended)).isInstanceOf(
                de.paladinsinn.torg.cen.application.port.in.ConcurrentArticleChangeException.class);
    }

    @Test
    void anAcknowledgedNoticeOfAnArticleThatLinksToItsOwnOperativeStaysAway() {
        service.ingest(operative(1));
        articles.save(only().withVariant(new ArticleVariant("en", "SYN", "SYN",
                "[x](https://dcis.example.org/operative/" + operative(1).ref().id() + ")"), NOW)
                .withLinkedOperatives(Set.of(operative(1).ref())));
        service.ingest(operative(2).toBuilder().newsConsent(false).build());
        assertThat(only().notice()).isEqualTo(SourceNotice.SOURCE_CONSENT_ENDED);
        Article acknowledged = articles.save(only().acknowledgeNotice(NOW));
        service.ingest(operative(3));
        assertThat(only()).isEqualTo(acknowledged);
    }

    /** The operative is unknown, for example after a migration, and the articles have the notice already. */
    @Test
    void theFirstEventWithAConsentReplacesTheNoticeOfTheArticlesThatLinkToTheOperative() {
        Article mission = articles.put(linking(SourceKind.MISSION, 1, ArticleState.RELEASED, operative(1).ref())
                .noticed(SourceNotice.SOURCE_CONSENT_ENDED, NOW));
        assertThat(service.ingest(operative(1))).isEqualTo(IngestionResult.CREATED);
        assertThat(articles.articles.get(mission.id()).notice()).isEqualTo(SourceNotice.SOURCE_CHANGED);
        assertThat(articles.findBySource(operative(1).ref())).hasSize(1);
    }

    /** "A repeated event without a consent": only an article that missed the notice gets it. */
    @Test
    void aRepeatedEventWithoutAConsentRepairsOnlyMissingNotices() {
        service.ingest(operative(1));
        SourceObject ended = operative(2).toBuilder().newsConsent(false).build();
        service.ingest(ended);
        SourceRef hero = ended.ref();
        Article missed = articles.put(linking(SourceKind.MISSION, 1, ArticleState.RELEASED, hero));
        Article changed = articles.put(linking(SourceKind.MISSION, 2, ArticleState.RELEASED, hero)
                .noticed(SourceNotice.SOURCE_CHANGED, NOW));
        Article later = articles.put(linking(SourceKind.MISSION, 3, ArticleState.IN_EDIT, hero).toBuilder()
                .modified(NOW.plusSeconds(1)).build());
        Article noticed = articles.put(linking(SourceKind.MISSION, 4, ArticleState.RELEASED, hero)
                .noticed(SourceNotice.SOURCE_CONSENT_ENDED, NOW));
        Article removed = articles.put(linking(SourceKind.MISSION, 5, ArticleState.RELEASED, hero)
                .noticed(SourceNotice.SOURCE_PSEUDONYMIZED, NOW));

        assertThat(service.ingest(ended)).isEqualTo(IngestionResult.DUPLICATE);

        assertThat(List.of(missed, changed)).allSatisfy(article -> assertThat(articles.articles.get(article.id()).notice())
                .isEqualTo(SourceNotice.SOURCE_CONSENT_ENDED));
        assertThat(articles.articles.values()).contains(later, noticed, removed);

        articles.articles.replace(missed.id(), missed);
        assertThat(service.ingest(ended.toBuilder().version(3).build())).isEqualTo(IngestionResult.UPDATED);
        assertThat(articles.articles.get(missed.id()).notice()).as("a later event repairs as well")
                .isEqualTo(SourceNotice.SOURCE_CONSENT_ENDED);
    }

    @Test
    void theLinksOfAGeneratedDraftAreRead() {
        SourceObject linked = mission(1).toBuilder().summary("[x](/operative/" + new UUID(0, 9) + ")").build();
        service.ingest(linked);
        assertThat(only().linkedOperatives()).extracting(SourceRef::id).containsExactly(new UUID(0, 9));
        service.ingest(mission(2));
        assertThat(only().linkedOperatives()).as("rendered again").isEmpty();
    }

    private SourceObject stored() {
        return sources.records.values().iterator().next().source();
    }

    @Test
    void anObjectWithoutACedGetsTheOneOfTheCampaignAtItsReceiptAndKeepsIt() {
        SourceObject undated = mission(1).toBuilder().ced(null).build();
        campaigns.advance(new Campaign(Campaign.ONLY_SLUG, 1, LocalDate.of(2018, 3, 1)));

        assertThat(service.ingest(undated)).isEqualTo(IngestionResult.CREATED);
        campaigns.advance(new Campaign(Campaign.ONLY_SLUG, 2, LocalDate.of(2018, 4, 1)));
        assertThat(service.ingest(undated)).isEqualTo(IngestionResult.DUPLICATE);
        assertThat(service.ingest(undated.toBuilder().version(2).build())).isEqualTo(IngestionResult.UPDATED);

        assertThat(stored().ced()).isEqualTo(LocalDate.of(2018, 3, 1));
        assertThat(stored().cedAssigned()).isTrue();
    }

    @Test
    void withoutAnEventOfTheCampaignTheCedIsTheStartOfThePossibilityWars() {
        service.ingest(mission(1).toBuilder().ced(null).build());

        assertThat(stored().ced()).isEqualTo("2017-04-02");
    }

    @Test
    void aCedThatArrivesLaterChangesDraftsButGivesNoNotice() {
        SourceObject undated = SourceObject.builder().ref(new SourceRef(SourceKind.DECISION_POINT, new UUID(0, 3)))
                .version(1).name("SYN Point").summary("SYN summary").build();
        service.ingest(undated);
        List<Article> drafts = List.copyOf(articles.articles.values());
        Article released = articles.save(drafts.get(1).release(NOW));

        assertThat(service.ingest(undated.toBuilder().version(2).modified(NOW).ced(LocalDate.of(2018, 3, 7)).build()))
                .isEqualTo(IngestionResult.UPDATED);

        assertThat(stored()).satisfies(source -> {
            assertThat(source.ced()).isEqualTo("2018-03-07");
            assertThat(source.cedAssigned()).isFalse();
            assertThat(source.version()).isEqualTo(2);
        });
        assertThat(articles.articles.get(released.id())).isEqualTo(released);
        assertThat(articles.articles.get(drafts.getFirst().id()).version()).as("rendered again").isEqualTo(1);

        // a change of a CED that the DCIS sent is a change like every other
        service.ingest(undated.toBuilder().version(3).ced(LocalDate.of(2018, 3, 8)).build());
        assertThat(articles.articles.get(released.id()).notice()).isEqualTo(SourceNotice.SOURCE_CHANGED);
    }

    @Test
    void aCedOfADeletedObjectLeavesItsArticlesAlone() {
        SourceObject deleted = mission(1).toBuilder().ced(null).deleted(NOW).build();
        service.ingest(mission(1).toBuilder().ced(null).build());
        service.ingest(deleted.toBuilder().version(2).build());
        Article article = articles.articles.values().iterator().next();

        service.ingest(deleted.toBuilder().version(2).ced(LocalDate.of(2018, 3, 7)).build());

        assertThat(stored().ced()).isEqualTo("2018-03-07");
        assertThat(articles.articles.values()).containsExactly(article);
    }

    @Test
    void onlyThePseudonymisationErasesTheFormerTextsAndOnlyOnce() {
        service.ingest(operative(1));
        service.ingest(operative(2).toBuilder().newsConsent(false).build());
        assertThat(articles.forgottenOperatives).as("the end of a consent erases nothing").isEmpty();

        service.ingest(pseudonymised(3));
        service.ingest(pseudonymised(3));
        service.ingest(pseudonymised(4));

        assertThat(articles.forgottenOperatives).containsExactly(operative(1).ref());
    }

    @Test
    void thePseudonymisationErasesTheFormerTextsAlsoWithoutASourceCopy() {
        service.ingest(pseudonymised(3));

        assertThat(articles.forgottenOperatives).containsExactly(operative(1).ref());
    }

    /** An article about the source object in a faction that the object does not name. */
    private Article foreign(final SourceRef source, final ArticleState state) {
        return articles.put(linking(source.kind(), 1, state).toBuilder().source(source).build());
    }

    /** ADR-065, "No second article": the faction and the state of the existing article do not matter. */
    @ParameterizedTest
    @EnumSource(ArticleState.class)
    void theFirstEventCreatesNoArticleBesideAnArticleOfAnotherFaction(final ArticleState state) {
        Article existing = foreign(mission(1).ref(), state);

        assertThat(service.ingest(mission(1))).isEqualTo(IngestionResult.CREATED);

        assertThat(articles.articles.values()).containsExactly(existing);
    }

    @Test
    void theFirstEventOfADecisionPointCreatesNoDraftsBesideAnExistingArticle() {
        SourceObject point = SourceObject.builder().ref(new SourceRef(SourceKind.DECISION_POINT, new UUID(0, 2)))
                .version(0).name("SYN Point").build();
        Article existing = foreign(point.ref(), ArticleState.RELEASED);

        service.ingest(point);

        assertThat(articles.articles.values()).containsExactly(existing);
    }

    @Test
    void aChangeOfTheSourceWithANewFactionCreatesNoSecondArticle() {
        service.ingest(mission(1));
        UUID first = only().id();
        SourceObject moved = mission(2).toBuilder().factions(Set.of("synthetic-faction", "other-faction")).build();

        assertThat(service.ingest(moved)).isEqualTo(IngestionResult.UPDATED);
        assertThat(service.ingest(moved)).isEqualTo(IngestionResult.DUPLICATE);

        assertThat(articles.articles.values()).singleElement().satisfies(article -> {
            assertThat(article.id()).isEqualTo(first);
            assertThat(article.sortedVariants().getFirst().text()).as("only the existing article changes")
                    .contains("SYN description v2");
        });
    }

    @Test
    void aNewConsentCreatesNoArticleBesideAnArticleOfAnotherFaction() {
        service.ingest(operative(1).toBuilder().newsConsent(false).build());
        Article existing = foreign(operative(1).ref(), ArticleState.WITHDRAWN);

        service.ingest(operative(2));

        assertThat(articles.articles.values()).containsExactly(existing);
    }

    @Test
    void theFirstEventWithAConsentOnlyReplacesTheNoticeOfAnExistingArticle() {
        Article existing = articles.put(foreign(operative(1).ref(), ArticleState.RELEASED)
                .noticed(SourceNotice.SOURCE_CONSENT_ENDED, NOW));

        assertThat(service.ingest(operative(1))).isEqualTo(IngestionResult.CREATED);

        assertThat(articles.articles.values()).singleElement().satisfies(article -> {
            assertThat(article.id()).isEqualTo(existing.id());
            assertThat(article.notice()).isEqualTo(SourceNotice.SOURCE_CHANGED);
        });
    }

    @Test
    void anUpdateAfterTheDeletionOfTheOnlyArticleCreatesNoNewOne() {
        service.ingest(mission(1));
        articles.articles.clear();

        service.ingest(mission(2));
        service.ingest(mission(2));

        assertThat(articles.articles).isEmpty();
    }

    /** The factions of the repeated event: the one of the article, another one, and an additional one. */
    static Stream<Arguments> repeats() {
        return Stream.of(ArticleState.IN_EDIT, ArticleState.RELEASED, ArticleState.WITHDRAWN).flatMap(state ->
                Stream.of(Set.of("synthetic-faction"), Set.of("other-faction"),
                        Set.of("synthetic-faction", "other-faction")).map(factions -> Arguments.of(state, factions)));
    }

    /**
     * The duplicates of the production: a copy of before the consent counts as one without a consent, so the repeated
     * event began a consent, and a faction without an article got a second one.
     */
    @ParameterizedTest
    @MethodSource("repeats")
    void theRepeatOfAllConsentsCreatesNoSecondArticleAboutAnOperative(final ArticleState state,
                                                                      final Set<String> factions) {
        SourceObject repeated = operative(1).toBuilder().factions(factions).build();
        sources.save(new SourceRecord(operative(1).toBuilder().newsConsent(null).build(), NOW));
        Article existing = articles.put(linking(SourceKind.OPERATIVE, 4, state).toBuilder().source(repeated.ref())
                .faction("synthetic-faction").notice(SourceNotice.SOURCE_CONSENT_ENDED).build());

        assertThat(service.ingest(repeated)).isEqualTo(IngestionResult.UPDATED);
        assertThat(service.ingest(repeated)).isEqualTo(IngestionResult.DUPLICATE);
        assertThat(service.ingest(repeated)).isEqualTo(IngestionResult.DUPLICATE);

        assertThat(articles.articles.values()).singleElement().satisfies(article -> {
            assertThat(article.id()).isEqualTo(existing.id());
            assertThat(article.faction()).isEqualTo("synthetic-faction");
            assertThat(article.state()).isEqualTo(state);
            assertThat(article.variants()).isEqualTo(existing.variants());
        });
    }

    @ParameterizedTest
    @EnumSource(SourceKind.class)
    void theRepeatOfAnyKindWithOtherFactionsCreatesNoSecondArticle(final SourceKind kind) {
        SourceObject first = operative(1).toBuilder().ref(new SourceRef(kind, new UUID(0, 8))).build();
        sources.save(new SourceRecord(first, NOW));
        Article existing = foreign(first.ref(), ArticleState.RELEASED);

        for (int version = 1; version <= 3; version++) {
            service.ingest(first.toBuilder().version(version).factions(Set.of("delphi-council", "synthetic-faction"))
                    .build());
        }

        assertThat(articles.articles.values()).singleElement().extracting(Article::id).isEqualTo(existing.id());
    }
}
