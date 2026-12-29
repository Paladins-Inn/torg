/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen;

import de.paladinsinn.torg.cen.application.port.in.ArticleEditorCommand;
import de.paladinsinn.torg.cen.application.port.in.ArticleLinkCommand;
import de.paladinsinn.torg.cen.application.port.in.SeenArticle;
import de.paladinsinn.torg.cen.application.port.in.SourceEventCommand;
import de.paladinsinn.torg.cen.application.port.in.SourceEventCommand.IngestionResult;
import de.paladinsinn.torg.cen.application.port.out.ArticlePersistencePort;
import de.paladinsinn.torg.cen.application.port.out.SourcePersistencePort;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleRuleException;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.EditorCaller;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceNotice;
import de.paladinsinn.torg.cen.domain.SourceObject;
import de.paladinsinn.torg.cen.domain.SourceRecord;
import de.paladinsinn.torg.cen.events.DcisEventMapper;
import de.paladinsinn.torg.cen.events.OperativeUpdatedV1;
import de.paladinsinn.torg.cen.links.UnreadArticleLinks;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The consent for operatives in Core Earth News against the database (ADR-041, ADR-065): the links that readers can
 * follow count, whatever the Markdown looks like, a withdrawal beside an editor leaves no released article without the
 * notice, and a new consent hides no other change. The data is generated in the test.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class OperativeConsentRulesIT {
    private static final SeenArticle DRAFT = new SeenArticle(ArticleState.DRAFT, null);
    private static final EditorCaller EDITOR = new EditorCaller(null, false, Set.of(EditorNewsData.FACTION));

    @Autowired
    private ArticleEditorCommand editor;
    @Autowired
    private SourceEventCommand ingestion;
    @Autowired
    private SourcePersistencePort sources;
    @Autowired
    private ArticlePersistencePort articles;
    @Autowired
    private ArticleLinkCommand links;
    @Autowired
    private DcisEventMapper mapper;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private PlatformTransactionManager transactions;
    private EditorNewsData data;

    /** What a page that is opened now shows about the article. */
    private SeenArticle seen(final UUID article) {
        return articles.findById(article).map(SeenArticle::of).orElse(DRAFT);
    }

    @BeforeEach
    void setUp() {
        data = new EditorNewsData(sources, articles);
    }

    @AfterEach
    void removeArticles() {
        // The ingestion gives its drafts random ids.
        jdbc.update("DELETE FROM cen_article WHERE source_id::text LIKE ?", EditorNewsData.ID_PREFIX + "%");
        EditorNewsData.remove(jdbc);
    }

    private SourceObject operative(final boolean consent) {
        SourceObject operative = with(data.source(SourceKind.OPERATIVE, "SYN-ED Hero"), 2, consent);
        ingestion.ingest(operative);
        return operative;
    }

    private static SourceObject with(final SourceObject operative, final int version, final boolean consent) {
        return operative.toBuilder().version(version).name("SYN-ED Hero").newsConsent(consent).build();
    }

    private static ArticleVariant text(final String text) {
        return new ArticleVariant("en", "SYN-ED Mission", "SYN-ED teaser.", text);
    }

    private static ArticleVariant link(final UUID operative) {
        return text("[x](https://dcis.example.org/operative/" + operative + ")");
    }

    private Article stored(final Article article) {
        return articles.findById(article.id()).orElseThrow();
    }

    private Article release(final Article article) {
        return editor.release(EDITOR, article.id(), seen(article.id()));
    }

    /** An article about a mission that links to the operative, released while the consent existed. */
    private Article releasedWithLink(final SourceObject operative) {
        Article draft = data.draft(SourceKind.MISSION, "SYN-ED Mission");
        return release(editor.saveVariant(EDITOR, draft.id(), seen(draft.id()), link(operative.ref().id())));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "[x](https://dcis.example.org/%6Fperative/ID)",
        "[x](https://dcis.example.org/oper&#97;tive/ID)",
        "[x](https://dcis.example.org\\/operative\\/ID)",
        "[x][hero]\n\n[hero]: https://dcis.example.org/%6fperative/ID",
        "[x](https://dcis.example.org/operative/../operative/./ID)",
        "<a href=\"https://dcis.example.org/operative&#x2F;ID\">x</a>"
    })
    void everyLinkThatReadersCanFollowCounts(final String markdown) {
        SourceObject hero = operative(false);
        UUID id = hero.ref().id();
        Article draft = data.draft(SourceKind.MISSION, "SYN-ED Mission");
        Article edited = editor.saveVariant(EDITOR, draft.id(), seen(draft.id()),
                text(markdown.replace("ID", id.toString())));

        assertThatThrownBy(() -> release(edited)).isInstanceOfSatisfying(ArticleRuleException.class,
                rule -> assertThat(rule.getOperatives()).containsExactly(hero.ref()));
        assertThat(articles.findLinkingTo(hero.ref())).extracting(Article::id).containsExactly(draft.id());
        jdbc.update("UPDATE cen_source SET received = '2020-01-01T00:00:00Z' WHERE source_id = ?", id);
        sources.deleteWithoutArticlesReceivedBefore(Instant.parse("2020-01-02T00:00:00Z"));
        assertThat(sources.find(hero.ref())).as("the copy stays").isPresent();
    }

    @Test
    void anAddressThatReadersCannotFollowIsNoLink() {
        SourceObject hero = operative(false);
        Article draft = data.draft(SourceKind.MISSION, "SYN-ED Mission");
        Article edited = editor.saveVariant(EDITOR, draft.id(), seen(draft.id()),
                text("`https://dcis.example.org/operative/" + hero.ref().id() + "`"));
        assertThat(release(edited).state()).isEqualTo(ArticleState.RELEASED);
    }

    /**
     * Runs a step in a transaction, starts another one beside it, and commits as soon as the other one waits for a row
     * or is done.
     */
    private <T> Future<T> beside(final ExecutorService other, final Runnable first, final Callable<T> second) {
        return new TransactionTemplate(transactions).execute(status -> {
            first.run();
            Future<T> started = other.submit(second);
            Awaitility.await().atMost(Duration.ofSeconds(60)).until(() -> started.isDone() || jdbc.queryForObject(
                    "SELECT count(*) FROM pg_stat_activity WHERE wait_event_type = 'Lock'", Integer.class) > 0);
            return started;
        });
    }

    @Test
    void aWithdrawalAfterTheCheckOfAnEditorFindsTheNewLink() throws Exception {
        SourceObject hero = operative(true);
        Article released = release(data.draft(SourceKind.MISSION, "SYN-ED Mission"));
        try (ExecutorService broker = Executors.newSingleThreadExecutor()) {
            beside(broker, () -> editor.saveVariant(EDITOR, released.id(), SeenArticle.of(released), link(hero.ref().id())),
                    () -> ingestion.ingest(with(hero, 3, false))).get(60, TimeUnit.SECONDS);
        }
        assertThat(stored(released).state()).isEqualTo(ArticleState.RELEASED);
        assertThat(stored(released).notice()).isEqualTo(SourceNotice.SOURCE_CONSENT_ENDED);
    }

    @Test
    void anEditorDuringAWithdrawalWaitsForItAndIsRefused() throws Exception {
        SourceObject hero = operative(true);
        Article released = release(data.draft(SourceKind.MISSION, "SYN-ED Mission"));
        Article inEdit = data.draft(SourceKind.MISSION, "SYN-ED Mission");
        Article prepared = editor.saveVariant(EDITOR, inEdit.id(), seen(inEdit.id()),
                text("[x](https://dcis.example.org/%6Fperative/" + hero.ref().id() + ")"));
        try (ExecutorService editors = Executors.newSingleThreadExecutor()) {
            Future<Article> change = beside(editors, () -> ingestion.ingest(with(hero, 3, false)),
                    () -> editor.saveVariant(EDITOR, released.id(), SeenArticle.of(released), link(hero.ref().id())));
            assertThatThrownBy(() -> change.get(60, TimeUnit.SECONDS)).cause().isInstanceOf(ArticleRuleException.class);
            ingestion.ingest(with(hero, 4, true));
            Article again = stored(prepared);
            Future<Article> release = beside(editors, () -> ingestion.ingest(with(hero, 5, false)),
                    () -> release(again));
            assertThatThrownBy(() -> release.get(60, TimeUnit.SECONDS)).cause().isInstanceOf(ArticleRuleException.class);
        }
        assertThat(stored(released).variants().get("en").text()).isEqualTo("SYN-ED text.");
        assertThat(stored(prepared).state()).isEqualTo(ArticleState.IN_EDIT);
    }

    /** A released article that missed the notice, for example because a former version processed the event. */
    @Test
    void aRepeatedEventWithoutAConsentRepairsAMissingNotice() {
        SourceObject hero = operative(true);
        Article released = releasedWithLink(hero);
        ingestion.ingest(with(hero, 3, false));
        jdbc.update("UPDATE cen_article SET notice = NULL WHERE id = ?", released.id());

        assertThat(ingestion.ingest(with(hero, 3, false))).isEqualTo(IngestionResult.DUPLICATE);
        assertThat(stored(released).notice()).isEqualTo(SourceNotice.SOURCE_CONSENT_ENDED);

        Article acknowledged = editor.acknowledgeNotice(EDITOR, released.id(), seen(released.id()));
        assertThat(ingestion.ingest(with(hero, 3, false))).isEqualTo(IngestionResult.DUPLICATE);
        assertThat(stored(released).notice()).as("an editor has read it").isNull();
        assertThat(stored(released).version()).isEqualTo(acknowledged.version());
    }

    @Test
    void aNewConsentTellsTheEditorsThatTheSourceMayHaveChanged() {
        SourceObject hero = operative(true);
        Article about = articles.findBySource(hero.ref()).getFirst();
        Article released = release(editor.saveVariant(EDITOR, about.id(), seen(about.id()), text("SYN-ED text.")));
        Article linking = releasedWithLink(hero);
        ingestion.ingest(with(hero, 3, false));
        sources.save(new SourceRecord(sources.find(linking.source()).orElseThrow().source().toBuilder()
                .deleted(Instant.parse("2026-12-28T00:00:00Z")).build(), Instant.now()));

        ingestion.ingest(with(hero, 4, true).toBuilder().summary("SYN-ED new").build());

        assertThat(stored(released).notice()).isEqualTo(SourceNotice.SOURCE_CHANGED);
        assertThat(stored(linking).notice()).as("the mission was deleted").isEqualTo(SourceNotice.SOURCE_DELETED);
    }

    @Test
    void theFirstEventOfAnUnknownOperativeWithAConsentReplacesTheNotice() {
        SourceObject hero = operative(true);
        Article released = releasedWithLink(hero);
        ingestion.ingest(with(hero, 3, false));
        jdbc.update("DELETE FROM cen_article WHERE source_id = ?", hero.ref().id());
        jdbc.update("DELETE FROM cen_source WHERE source_id = ?", hero.ref().id());

        assertThat(ingestion.ingest(with(hero, 4, true))).isEqualTo(IngestionResult.CREATED);

        assertThat(stored(released).notice()).isEqualTo(SourceNotice.SOURCE_CHANGED);
        assertThat(articles.findBySource(hero.ref())).as("and the draft").hasSize(1);
    }

    @Test
    void aRedeliveredEventWithNanosecondsIsARepetition() {
        OperativeUpdatedV1 event = new OperativeUpdatedV1();
        event.setId(data.source(SourceKind.OPERATIVE, "SYN-ED Hero").ref().id());
        event.setVersion(7);
        event.setCreated(OffsetDateTime.parse("2026-12-28T10:00:00.123456789Z"));
        event.setModified(OffsetDateTime.parse("2026-12-28T11:00:00.987654321Z"));
        event.setFaction(EditorNewsData.FACTION);
        event.setName("SYN-ED Hero");
        event.setNewsConsent(true);

        assertThat(ingestion.ingest(mapper.toSource(event))).isEqualTo(IngestionResult.UPDATED);
        assertThat(ingestion.ingest(mapper.toSource(event))).isEqualTo(IngestionResult.DUPLICATE);
        assertThat(mapper.toSource(event).modified()).isEqualTo(mapper.toSource(event).modified()
                .truncatedTo(ChronoUnit.MICROS));
    }

    /** The migration step of the application: an article of before, whose link is hidden from every SQL statement. */
    @Test
    void theLinksOfFormerArticlesAreReadAtTheStart() {
        SourceObject hero = operative(true);
        Article released = releasedWithLink(hero);
        jdbc.update("UPDATE cen_article_variant SET text = ? WHERE article_id = ?",
                "[x](https://dcis.example.org/%6Fperative/" + hero.ref().id() + ")", released.id());
        jdbc.update("UPDATE cen_article SET linked_operatives = NULL WHERE id = ?", released.id());
        sources.save(new SourceRecord(with(hero, 3, false), Instant.now()));

        new UnreadArticleLinks(links).afterSingletonsInstantiated();
        new UnreadArticleLinks(links).afterSingletonsInstantiated();

        assertThat(links.findUnread()).isEmpty();
        assertThat(stored(released).linkedOperatives()).containsExactly(hero.ref());
        assertThat(stored(released).notice()).isEqualTo(SourceNotice.SOURCE_CONSENT_ENDED);
        assertThat(stored(released).version()).as("once").isEqualTo(released.version() + 1);
    }

    private SourceObject pseudonymised(final SourceObject hero) {
        return with(hero, 3, false).toBuilder().pseudonymized(true).deleted(Instant.now()).build();
    }

    private int formerNames(final SourceObject hero) {
        return jdbc.queryForObject("SELECT count(*) FROM cen_article_variant_aud WHERE text LIKE ?", Integer.class,
                "%" + hero.ref().id() + "%");
    }

    /** The first new link to an operative beside its pseudonymisation: no order leaves the name in the change log. */
    @Test
    void aSaveBeforeAPseudonymisationIsErasedByIt() throws Exception {
        SourceObject hero = operative(true);
        Article draft = data.draft(SourceKind.MISSION, "SYN-ED Mission");
        try (ExecutorService broker = Executors.newSingleThreadExecutor()) {
            Future<IngestionResult> event = beside(broker,
                    () -> editor.saveVariant(EDITOR, draft.id(), DRAFT, link(hero.ref().id())),
                    () -> ingestion.ingest(pseudonymised(hero)));
            assertThat(event.get(60, TimeUnit.SECONDS)).isEqualTo(IngestionResult.UPDATED);
        }
        assertThat(formerNames(hero)).isZero();
    }

    @Test
    void aSaveDuringAPseudonymisationWaitsForItAndErasesItself() throws Exception {
        SourceObject hero = operative(true);
        Article draft = data.draft(SourceKind.MISSION, "SYN-ED Mission");
        try (ExecutorService editors = Executors.newSingleThreadExecutor()) {
            Future<Article> save = beside(editors, () -> ingestion.ingest(pseudonymised(hero)),
                    () -> editor.saveVariant(EDITOR, draft.id(), DRAFT, link(hero.ref().id())));
            assertThat(save.get(60, TimeUnit.SECONDS).linkedOperatives()).contains(hero.ref());
        }
        assertThat(formerNames(hero)).isZero();
    }

    /**
     * The duplicates of the production: the migration of the consent emptied the copies of the operatives and marked them
     * with an invalid fingerprint, and then the DCIS sent all objects again with their consent.
     */
    @ParameterizedTest
    @CsvSource({
        "IN_EDIT, synthetic-faction", "IN_EDIT, other-faction", "IN_EDIT, synthetic-faction;other-faction",
        "RELEASED, synthetic-faction", "RELEASED, other-faction", "RELEASED, synthetic-faction;other-faction",
        "WITHDRAWN, synthetic-faction", "WITHDRAWN, other-faction", "WITHDRAWN, synthetic-faction;other-faction"
    })
    void theRepeatOfAllConsentsCreatesNoSecondArticle(final ArticleState state, final String factions) {
        SourceObject hero = operative(true);
        Article draft = articles.findBySource(hero.ref()).getFirst();
        editor.saveVariant(EDITOR, draft.id(), seen(draft.id()), text("SYN-ED own words."));
        if (state != ArticleState.IN_EDIT) {
            editor.release(EDITOR, draft.id(), seen(draft.id()));
        }
        if (state == ArticleState.WITHDRAWN) {
            editor.withdraw(EDITOR, draft.id());
        }
        jdbc.update("UPDATE cen_source SET news_consent = false, name = NULL, summary = NULL, image_url = NULL, xp = NULL,"
                + " fingerprint = 'consent-unknown' WHERE source_id = ?", hero.ref().id());
        jdbc.update("UPDATE cen_article SET notice = 'SOURCE_CONSENT_ENDED', version = version + 1 WHERE id = ?", draft.id());

        SourceObject repeated = hero.toBuilder().factions(Set.of(factions.split(";"))).build();
        assertThat(ingestion.ingest(repeated)).isEqualTo(IngestionResult.UPDATED);
        assertThat(ingestion.ingest(repeated)).isEqualTo(IngestionResult.DUPLICATE);
        assertThat(ingestion.ingest(repeated)).isEqualTo(IngestionResult.DUPLICATE);

        assertThat(articles.findBySource(hero.ref())).singleElement().satisfies(article -> {
            assertThat(article.id()).isEqualTo(draft.id());
            assertThat(article.faction()).isEqualTo(EditorNewsData.FACTION);
            assertThat(article.state()).isEqualTo(state);
            assertThat(article.variants().get("en").text()).isEqualTo("SYN-ED own words.");
        });
    }
}
