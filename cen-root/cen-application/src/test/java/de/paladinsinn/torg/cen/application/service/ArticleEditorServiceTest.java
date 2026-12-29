/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import de.paladinsinn.torg.cen.application.port.in.ArticleNotFoundException;
import de.paladinsinn.torg.cen.application.port.in.ConcurrentArticleChangeException;
import de.paladinsinn.torg.cen.application.port.in.DcisLinkOption;
import de.paladinsinn.torg.cen.application.port.in.EditorArticleSummary;
import de.paladinsinn.torg.cen.application.port.in.SeenArticle;
import de.paladinsinn.torg.cen.application.port.in.WorkList;
import de.paladinsinn.torg.cen.application.port.in.WorkListTab;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleFilter;
import de.paladinsinn.torg.cen.domain.ArticleRuleException;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.EditorCaller;
import de.paladinsinn.torg.cen.domain.FactionCatalogue;
import de.paladinsinn.torg.cen.domain.LinkPolicy;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceNotice;
import de.paladinsinn.torg.cen.domain.SourceObject;
import de.paladinsinn.torg.cen.domain.SourceRecord;
import de.paladinsinn.torg.cen.domain.SourceRef;
import de.paladinsinn.torg.cen.domain.event.ArticleChanged;
import de.paladinsinn.torg.cen.domain.event.ArticleChanged.Change;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The use cases of the editors (ADR-065): the commands with the scope and state checks, the article lists, the
 * DCIS link picker, and the check of Torg Codex links.
 */
class ArticleEditorServiceTest {
    private static final SeenArticle DRAFT = new SeenArticle(ArticleState.DRAFT, null);
    private static final Instant NOW = Instant.parse("2026-12-27T12:00:00Z");
    private static final FactionCatalogue FACTIONS = new FactionCatalogue(List.of("delphi-council",
            "synthetic-faction"));
    private static final LinkPolicy LINKS = new LinkPolicy("https://dcis.example.org", "https://codex.example.org");
    private static final EditorCaller ALL = new EditorCaller(UUID.randomUUID(), true, Set.of());
    private static final EditorCaller SYNTHETIC = new EditorCaller(UUID.randomUUID(), false,
            Set.of("synthetic-faction"));
    private static final EditorCaller NOBODY = new EditorCaller(null, false, Set.of());
    private static final ArticleVariant EN = new ArticleVariant("en", "SYN Title", "SYN teaser", "SYN text");

    private final List<ArticleChanged> events = new ArrayList<>();
    /** The page size of the work list. */
    private static final int SIZE = 25;
    private InMemoryStores.Articles articles;
    private InMemoryStores.Sources sources;
    private ArticleEditorService service;
    private Article draft;

    /** What a page that is opened now shows about the article. */
    private SeenArticle seen(final UUID article) {
        return articles.findById(article).map(SeenArticle::of).orElse(DRAFT);
    }

    @BeforeEach
    void setUp() {
        articles = new InMemoryStores.Articles();
        sources = new InMemoryStores.Sources();
        service = new ArticleEditorService(articles, sources, FACTIONS, LINKS, Clock.fixed(NOW, ZoneOffset.UTC),
                java.time.Duration.ofDays(30), InMemoryStores.LINKS, events::add);
        SourceRef ref = new SourceRef(SourceKind.MISSION, new UUID(0, 1));
        sources.save(new SourceRecord(SourceObject.builder().ref(ref).version(1).name("SYN Mission").build(), NOW));
        draft = articles.put(Article.draft(UUID.randomUUID(), "synthetic-faction", ref, EN, NOW.minusSeconds(60)));
    }

    @Test
    void anEditorWritesReleasesAndWithdrawsAnArticle() {
        UUID image = UUID.randomUUID();
        Article edited = service.saveVariant(SYNTHETIC, draft.id(), seen(draft.id()),
                new ArticleVariant("de", "SYN Titel", "SYN Anriss", "SYN Text"));
        assertThat(edited.state()).isEqualTo(ArticleState.IN_EDIT);
        assertThat(edited.version()).isEqualTo(1);
        assertThat(edited.modified()).isEqualTo(NOW);

        Article withImage = service.attachImage(SYNTHETIC, draft.id(), seen(draft.id()), image);
        Article titled = service.setTitleImage(SYNTHETIC, draft.id(), seen(draft.id()), image);
        assertThat(titled.titleImage()).isEqualTo(image);
        assertThat(withImage.images()).containsExactly(image);
        Article detached = service.detachImage(SYNTHETIC, draft.id(), seen(draft.id()), image);
        assertThat(detached.images()).isEmpty();
        assertThat(detached.titleImage()).isNull();

        Article released = service.release(ALL, draft.id(), seen(draft.id()));
        assertThat(released.state()).isEqualTo(ArticleState.RELEASED);
        assertThat(service.withdraw(ALL, draft.id()).state()).isEqualTo(ArticleState.WITHDRAWN);

        articles.put(articles.findById(draft.id()).orElseThrow().noticed(SourceNotice.SOURCE_CHANGED, NOW));
        assertThat(service.acknowledgeNotice(SYNTHETIC, draft.id(), seen(draft.id())).notice()).isNull();
    }

    @Test
    void everyStoredChangePublishesItsEventAndARefusedOneNone() {
        UUID image = UUID.randomUUID();
        ArticleVariant german = new ArticleVariant("de", "SYN Titel", "SYN Anriss", "SYN Text");
        service.attachImage(SYNTHETIC, draft.id(), seen(draft.id()), image);
        service.saveContent(SYNTHETIC, draft.id(), seen(draft.id()), german, image);
        service.release(SYNTHETIC, draft.id(), seen(draft.id()));
        service.setTitleImage(SYNTHETIC, draft.id(), seen(draft.id()), null);
        service.detachImage(SYNTHETIC, draft.id(), seen(draft.id()), image);
        service.deleteVariant(SYNTHETIC, draft.id(), seen(draft.id()), "de");
        service.withdraw(SYNTHETIC, draft.id());
        articles.put(articles.findById(draft.id()).orElseThrow().noticed(SourceNotice.SOURCE_CHANGED, NOW));
        service.acknowledgeNotice(SYNTHETIC, draft.id(), seen(draft.id()));
        service.saveVariant(SYNTHETIC, draft.id(), seen(draft.id()), german);

        assertThat(events).extracting(ArticleChanged::change).containsExactly(Change.IMAGE_ADDED, Change.SAVED,
                Change.RELEASED, Change.SAVED, Change.IMAGE_REMOVED, Change.VARIANT_DELETED, Change.WITHDRAWN,
                Change.NOTICE_ACKNOWLEDGED, Change.SAVED);
        assertThat(events).extracting(ArticleChanged::article).containsOnly(draft.id());

        events.clear();
        assertThatThrownBy(() -> service.withdraw(ALL, draft.id())).isInstanceOf(ArticleRuleException.class);
        assertThatThrownBy(() -> service.release(ALL, draft.id(), new SeenArticle(ArticleState.DRAFT, SourceNotice.SOURCE_DELETED)))
                .isInstanceOf(ConcurrentArticleChangeException.class);
        assertThatThrownBy(() -> service.release(NOBODY, draft.id(), seen(draft.id()))).isInstanceOf(ArticleNotFoundException.class);
        assertThat(events).isEmpty();
    }

    @Test
    void commandsCheckScopeExistenceAndRules() {
        assertThatThrownBy(() -> service.release(new EditorCaller(null, false, Set.of("delphi-council")),
                draft.id(), seen(draft.id()))).isInstanceOf(ArticleNotFoundException.class);
        assertThatThrownBy(() -> service.release(ALL, UUID.randomUUID(), seen(UUID.randomUUID())))
                .isInstanceOf(ArticleNotFoundException.class);
        assertThatThrownBy(() -> service.withdraw(ALL, draft.id())).isInstanceOf(ArticleRuleException.class);
        assertThatThrownBy(() -> service.attachImage(ALL, draft.id(), seen(draft.id()), null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> service.detachImage(ALL, draft.id(), seen(draft.id()), null))
                .isInstanceOf(NullPointerException.class);
        assertThat(articles.findById(draft.id())).contains(draft);
    }

    @Test
    void aVariantIsDeletedByAnEditorOfTheFactionOnly() {
        Article translated = service.saveVariant(SYNTHETIC, draft.id(), seen(draft.id()),
                new ArticleVariant("de", "SYN Titel", "SYN Anriss", "SYN Text"));

        assertThatThrownBy(() -> service.deleteVariant(new EditorCaller(null, false, Set.of("delphi-council")),
                draft.id(), seen(draft.id()), "de")).isInstanceOf(ArticleNotFoundException.class);
        assertThatThrownBy(() -> service.deleteVariant(NOBODY, draft.id(), seen(draft.id()), "de"))
                .isInstanceOf(ArticleNotFoundException.class);
        assertThatThrownBy(() -> service.deleteVariant(SYNTHETIC, draft.id(), seen(draft.id()), "fr"))
                .isInstanceOf(ArticleRuleException.class);
        assertThat(articles.findById(draft.id())).contains(translated);

        assertThat(service.deleteVariant(SYNTHETIC, draft.id(), seen(draft.id()), "de")).satisfies(changed -> {
            assertThat(changed.variants()).containsOnlyKeys("en");
            assertThat(changed.version()).isEqualTo(2);
            assertThat(changed.modified()).isEqualTo(NOW);
        });
    }

    @Test
    void theListsShowOnlyTheFactionsOfTheEditor() {
        Article newer = articles.put(Article.draft(UUID.randomUUID(), "synthetic-faction",
                new SourceRef(SourceKind.REPORT, new UUID(0, 2)), EN, NOW));
        Article untitled = articles.put(Article.builder().id(UUID.randomUUID()).faction("synthetic-faction")
                .source(new SourceRef(SourceKind.OPERATIVE, new UUID(0, 3))).state(ArticleState.DRAFT).build());
        articles.put(Article.draft(UUID.randomUUID(), "delphi-council", newer.source(), EN, NOW));

        assertThat(service.editableFactions(ALL)).containsExactly("delphi-council", "synthetic-faction");
        assertThat(service.editableFactions(SYNTHETIC)).containsExactly("synthetic-faction");
        assertThat(service.articles(SYNTHETIC, all("synthetic-faction"), 1, SIZE).articles())
                .extracting(EditorArticleSummary::id)
                .containsExactly(newer.id(), draft.id(), untitled.id());
        assertThat(service.articles(SYNTHETIC, all("synthetic-faction"), 1, SIZE).articles())
                .filteredOn(s -> s.id().equals(untitled.id()))
                .singleElement().extracting(EditorArticleSummary::title).isEqualTo("");
        assertThat(service.articles(SYNTHETIC, all("synthetic-faction"), 1, SIZE).articles().getFirst()).satisfies(summary -> {
            assertThat(summary.title()).isEqualTo("SYN Title");
            assertThat(summary.kind()).isEqualTo(SourceKind.REPORT);
            assertThat(summary.state()).isEqualTo(ArticleState.DRAFT);
        });
        assertThat(service.articles(SYNTHETIC, all("delphi-council"), 1, SIZE)).isEqualTo(WorkList.EMPTY);
        assertThat(service.articles(ALL, all("unknown-faction"), 1, SIZE)).isEqualTo(WorkList.EMPTY);
    }

    private static ArticleFilter all(final String faction) {
        return new ArticleFilter(faction, null, null, false);
    }

    private Article another(final ArticleState state) {
        return draft.toBuilder().id(UUID.randomUUID()).source(new SourceRef(SourceKind.REPORT, UUID.randomUUID()))
                .state(state).build();
    }

    @Test
    void theWorkListHasPagesWithTheCountsOfAllPages() {
        for (int number = 0; number < SIZE; number++) {
            articles.put(another(ArticleState.DRAFT));
            articles.put(another(ArticleState.RELEASED));
        }

        WorkList second = service.articles(SYNTHETIC, all("synthetic-faction"), 2, SIZE);

        assertThat(second.page()).isEqualTo(2);
        assertThat(second.pages()).isEqualTo(3);
        assertThat(second.total()).isEqualTo(51);
        assertThat(second.articles()).hasSize(SIZE);
        assertThat(second.articles().getFirst().state()).isEqualTo(ArticleState.DRAFT);
        assertThat(second.articles().getLast().state()).isEqualTo(ArticleState.RELEASED);
        // a page outside the list is the first or the last one
        assertThat(service.articles(SYNTHETIC, all("synthetic-faction"), 0, SIZE).page()).isEqualTo(1);
        assertThat(service.articles(SYNTHETIC, all("synthetic-faction"), 99, SIZE)).satisfies(last -> {
            assertThat(last.page()).isEqualTo(3);
            assertThat(last.articles()).hasSize(1);
        });
        assertThat(service.articles(SYNTHETIC, all("synthetic-faction"), 9, 100)).satisfies(one -> {
            assertThat(one.page()).isEqualTo(1);
            assertThat(one.pages()).isEqualTo(1);
            assertThat(one.articles()).hasSize(51);
        });
    }

    /** Each tab counts its articles with the filters for the kind and the notice, but without the one for the state. */
    @Test
    void theCountsOfTheTabsIgnoreTheFilterForTheState() {
        articles.put(another(ArticleState.WITHDRAWN));
        articles.put(another(ArticleState.RELEASED));
        articles.put(another(ArticleState.RELEASED).noticed(SourceNotice.SOURCE_CHANGED, NOW));

        WorkList drafts = service.articles(SYNTHETIC, new ArticleFilter("synthetic-faction", Set.of(ArticleState.DRAFT),
                null, false), 1, SIZE);
        assertThat(drafts.total()).isEqualTo(1);
        assertThat(drafts.articles()).extracting(EditorArticleSummary::id).containsExactly(draft.id());
        assertThat(drafts.count(WorkListTab.UNPUBLISHED.states())).isEqualTo(2);
        assertThat(drafts.count(WorkListTab.PUBLISHED.states())).isEqualTo(2);

        WorkList reports = service.articles(SYNTHETIC, new ArticleFilter("synthetic-faction",
                WorkListTab.PUBLISHED.states(), SourceKind.REPORT, true), 1, SIZE);
        assertThat(reports.total()).isEqualTo(1);
        assertThat(reports.count(WorkListTab.UNPUBLISHED.states())).isZero();
        assertThat(service.articles(SYNTHETIC, new ArticleFilter("synthetic-faction", Set.of(ArticleState.IN_EDIT), null,
                false), 4, SIZE)).satisfies(empty -> {
                    assertThat(empty.articles()).isEmpty();
                    assertThat(empty.page()).isEqualTo(1);
                    assertThat(empty.pages()).isEqualTo(1);
                });
    }

    @Test
    void theArticleViewCarriesTheSourceForEditorsOnly() {
        assertThat(service.article(SYNTHETIC, draft.id())).get().satisfies(view -> {
            assertThat(view.article()).isEqualTo(draft);
            assertThat(view.source().name()).isEqualTo("SYN Mission");
            assertThat(view.dcisUrl()).isEqualTo("https://dcis.example.org/missions/" + new UUID(0, 1));
        });
        assertThat(service.article(NOBODY, draft.id())).isEmpty();
        Article orphan = articles.put(Article.draft(UUID.randomUUID(), "synthetic-faction",
                new SourceRef(SourceKind.BRIEFING, new UUID(0, 9)), EN, NOW));
        assertThat(service.article(ALL, orphan.id())).get().extracting(view -> view.source()).isNull();
    }

    @Test
    void theLinkPickerDisclosesNoUnpublishedObjectOfAnotherFaction() {
        sources.save(new SourceRecord(SourceObject.builder().ref(new SourceRef(SourceKind.REPORT, new UUID(0, 4)))
                .name("SYN Gone").factions(Set.of("synthetic-faction")).deleted(NOW).build(), NOW));
        sources.save(new SourceRecord(SourceObject.builder()
                .ref(new SourceRef(SourceKind.DECISION_POINT, new UUID(0, 5))).name("SYN Point").build(), NOW));
        sources.save(new SourceRecord(SourceObject.builder().ref(new SourceRef(SourceKind.MISSION, new UUID(0, 6)))
                .name("SYN Own Mission").factions(Set.of("synthetic-faction")).build(), NOW));
        sources.save(new SourceRecord(SourceObject.builder().ref(new SourceRef(SourceKind.REPORT, new UUID(0, 7)))
                .name("SYN Foreign Report").factions(Set.of("delphi-council")).build(), NOW));

        // the unpublished mission without faction and the report of delphi-council stay hidden from synthetic-faction
        assertThat(service.dcisLinks(SYNTHETIC, null, 10)).extracting(DcisLinkOption::name)
                .containsExactly("SYN Own Mission", "SYN Point");
        assertThat(service.dcisLinks(ALL, null, 10)).extracting(DcisLinkOption::name)
                .containsExactly("SYN Foreign Report", "SYN Own Mission", "SYN Point");
        assertThat(service.dcisLinks(SYNTHETIC, " point ", 10)).singleElement().satisfies(option -> {
            assertThat(option.kind()).isEqualTo(SourceKind.DECISION_POINT);
            assertThat(option.url()).isEqualTo("https://dcis.example.org/history/" + new UUID(0, 5));
            assertThat(option.id()).isEqualTo(new UUID(0, 5));
        });
        assertThat(service.dcisLinks(SYNTHETIC, "", 0)).hasSize(1);
        assertThat(service.dcisLinks(SYNTHETIC, "", 1000)).hasSize(2);
        assertThat(service.dcisLinks(NOBODY, "", 10)).isEmpty();
    }

    @Test
    void codexLinksAreCheckedAgainstTheBaseUrl() {
        assertThat(service.isCodexLink("https://codex.example.org/catalog/x")).isTrue();
        assertThat(service.isCodexLink("https://evil.example.org/catalog/x")).isFalse();
    }

    private SourceObject operative(final long id, final boolean consent) {
        SourceObject operative = SourceObject.builder().ref(new SourceRef(SourceKind.OPERATIVE, new UUID(9, id)))
                .version(1).name("SYN Hero " + id).newsConsent(consent).factions(Set.of("synthetic-faction")).build();
        sources.save(new SourceRecord(operative, NOW));
        return operative;
    }

    private static ArticleVariant linking(final String language, final UUID operative) {
        return new ArticleVariant(language, "SYN", "SYN", "[x](https://dcis.example.org/operative/" + operative + ")");
    }

    /** Operative consent: "Releasing an article that is about an operative or links to one". */
    @Test
    void anArticleIsReleasedOnlyWithTheConsentForEveryNamedOperative() {
        SourceObject allowed = operative(1, true);
        SourceObject refused = operative(2, false);
        Article about = articles.put(Article.draft(UUID.randomUUID(), "synthetic-faction", refused.ref(), EN, NOW));
        assertThatThrownBy(() -> service.release(ALL, about.id(), seen(about.id()))).isInstanceOfSatisfying(ArticleRuleException.class,
                rule -> assertThat(rule.getCode()).isEqualTo(ArticleRuleException.OPERATIVE_CONSENT));
        Article own = articles.put(Article.draft(UUID.randomUUID(), "synthetic-faction", allowed.ref(), EN, NOW));
        assertThat(service.release(ALL, own.id(), seen(own.id())).state()).isEqualTo(ArticleState.RELEASED);

        UUID unknown = UUID.randomUUID();
        int version = 0;
        for (UUID linked : List.of(refused.ref().id(), unknown)) {
            service.saveVariant(ALL, draft.id(), seen(draft.id()), linking("de", linked));
            version++;
            int current = version;
            assertThatThrownBy(() -> service.release(ALL, draft.id(), seen(draft.id())))
                    .isInstanceOfSatisfying(ArticleRuleException.class, rule -> {
                        assertThat(rule.getCode()).isEqualTo(ArticleRuleException.LINK_CONSENT);
                        assertThat(rule.getOperatives()).extracting(SourceRef::id).containsExactly(linked);
                    });
        }
        service.saveVariant(ALL, draft.id(), seen(draft.id()), linking("de", allowed.ref().id()));
        assertThat(service.release(ALL, draft.id(), seen(draft.id())).state()).isEqualTo(ArticleState.RELEASED);
        assertThat(service.dcisUrl(allowed.ref())).endsWith("/operative/" + allowed.ref().id());
    }

    /** "Adding a link to a released article" and "Editing a released article after the end of the consent". */
    @Test
    void aReleasedArticleGetsNoNewNameButKeepsTheOldOnes() {
        SourceObject first = operative(1, true);
        service.saveVariant(ALL, draft.id(), seen(draft.id()), linking("en", first.ref().id()));
        service.release(ALL, draft.id(), seen(draft.id()));
        UUID other = operative(2, false).ref().id();
        assertThatThrownBy(() -> service.saveContent(ALL, draft.id(), seen(draft.id()), linking("de", other), null))
                .isInstanceOf(ArticleRuleException.class);
        assertThatThrownBy(() -> service.saveVariant(ALL, draft.id(), seen(draft.id()), linking("de", other)))
                .isInstanceOf(ArticleRuleException.class);
        assertThat(articles.findById(draft.id()).orElseThrow().variants()).containsOnlyKeys("en");

        operative(1, false);
        assertThat(service.saveVariant(ALL, draft.id(), seen(draft.id()), new ArticleVariant("de", "SYN neu", "SYN", "SYN")).state())
                .as("an old link stays").isEqualTo(ArticleState.RELEASED);
        service.withdraw(ALL, draft.id());
        service.saveVariant(ALL, draft.id(), seen(draft.id()), new ArticleVariant("de", "SYN neu 2", "SYN", "SYN"));
        assertThatThrownBy(() -> service.release(ALL, draft.id(), seen(draft.id()))).as("not again without a consent")
                .isInstanceOf(ArticleRuleException.class);
        assertThat(service.dcisLinks(SYNTHETIC, "SYN Hero", 10)).as("the link picker").isEmpty();
        operative(1, true);
        assertThat(service.dcisLinks(SYNTHETIC, "SYN Hero", 10)).hasSize(1);
    }

    @Test
    void theLinksOfAVariantAreReadBeforeItIsStored() {
        UUID hero = UUID.randomUUID();
        assertThat(service.linkedOperatives(linking("de", hero))).extracting(SourceRef::id).containsExactly(hero);
        service.saveVariant(ALL, draft.id(), seen(draft.id()), linking("de", hero));
        assertThat(articles.findById(draft.id()).orElseThrow().linkedOperatives()).hasSize(1);
        assertThat(service.deleteVariant(ALL, draft.id(), seen(draft.id()), "de").linkedOperatives()).isEmpty();
    }

    /** The last save wins, but no form changes an article whose state or notice is another one than its page showed. */
    @Test
    void aContentChangesOnlyIfThePageShowedThePresentStateAndNotice() {
        UUID image = UUID.randomUUID();
        service.attachImage(SYNTHETIC, draft.id(), DRAFT, image);
        SeenArticle present = seen(draft.id());
        assertThat(present).isEqualTo(new SeenArticle(ArticleState.IN_EDIT, null));
        for (SeenArticle outdated : List.of(DRAFT, new SeenArticle(ArticleState.RELEASED, null), new SeenArticle(null, null),
                new SeenArticle(ArticleState.IN_EDIT, SourceNotice.SOURCE_PSEUDONYMIZED))) {
            Article before = articles.findById(draft.id()).orElseThrow();
            List<org.assertj.core.api.ThrowableAssert.ThrowingCallable> commands = List.of(
                    () -> service.saveVariant(SYNTHETIC, draft.id(), outdated, EN),
                    () -> service.saveContent(SYNTHETIC, draft.id(), outdated, EN, null),
                    () -> service.deleteVariant(SYNTHETIC, draft.id(), outdated, "en"),
                    () -> service.attachImage(SYNTHETIC, draft.id(), outdated, UUID.randomUUID()),
                    () -> service.setTitleImage(SYNTHETIC, draft.id(), outdated, image),
                    () -> service.detachImage(SYNTHETIC, draft.id(), outdated, image),
                    () -> service.release(SYNTHETIC, draft.id(), outdated));
            events.clear();

            assertThat(commands).allSatisfy(command -> assertThatThrownBy(command)
                    .isInstanceOf(ConcurrentArticleChangeException.class));

            assertThat(articles.findById(draft.id())).contains(before);
            assertThat(events).isEmpty();
        }
        // the same state and notice: the last save wins without a further question
        service.saveVariant(SYNTHETIC, draft.id(), present, EN);
        assertThat(service.saveVariant(SYNTHETIC, draft.id(), present,
                new ArticleVariant("en", "SYN last", "SYN", "SYN")).variants().get("en").title()).isEqualTo("SYN last");
    }

    @Test
    void onlyTheNoticeOfThePageIsAcknowledgedAndNoReleasePassesAnUnreadOne() {
        articles.put(draft.noticed(SourceNotice.SOURCE_CONSENT_ENDED, NOW));

        for (SeenArticle outdated : List.of(DRAFT, new SeenArticle(ArticleState.DRAFT, SourceNotice.SOURCE_CHANGED))) {
            assertThatThrownBy(() -> service.acknowledgeNotice(SYNTHETIC, draft.id(), outdated))
                    .isInstanceOf(ConcurrentArticleChangeException.class);
            assertThatThrownBy(() -> service.release(SYNTHETIC, draft.id(), outdated))
                    .isInstanceOf(ConcurrentArticleChangeException.class);
        }
        assertThat(articles.findById(draft.id()).orElseThrow()).satisfies(article -> {
            assertThat(article.notice()).isEqualTo(SourceNotice.SOURCE_CONSENT_ENDED);
            assertThat(article.state()).isEqualTo(ArticleState.DRAFT);
        });

        SeenArticle read = new SeenArticle(ArticleState.DRAFT, SourceNotice.SOURCE_CONSENT_ENDED);
        assertThat(service.release(SYNTHETIC, draft.id(), read).state()).isEqualTo(ArticleState.RELEASED);
        assertThat(service.acknowledgeNotice(SYNTHETIC, draft.id(), read).notice()).isNull();
    }

    @Test
    void anArticleIsReleasedAndWithdrawnOnlyOnce() {
        service.release(SYNTHETIC, draft.id(), DRAFT);
        assertThatThrownBy(() -> service.release(ALL, draft.id(), DRAFT))
                .isInstanceOf(ConcurrentArticleChangeException.class);
        assertThatThrownBy(() -> service.release(ALL, draft.id(), seen(draft.id())))
                .as("the state forbids it, whatever the page showed").isInstanceOf(ArticleRuleException.class);
        service.withdraw(SYNTHETIC, draft.id());
        assertThatThrownBy(() -> service.withdraw(ALL, draft.id())).isInstanceOf(ArticleRuleException.class);
    }

    @Test
    void aSelectionHoldsOnlyTheArticlesOfTheEditorInItsOrder() {
        Article second = articles.put(another(ArticleState.RELEASED).noticed(SourceNotice.SOURCE_CHANGED, NOW));
        Article foreign = articles.put(another(ArticleState.DRAFT).toBuilder().faction("delphi-council").build());

        assertThat(service.summaries(SYNTHETIC, List.of(second.id(), foreign.id(), UUID.randomUUID(), draft.id())))
                .extracting(EditorArticleSummary::id).containsExactly(second.id(), draft.id());
        assertThat(service.summaries(SYNTHETIC, List.of(second.id()))).singleElement().satisfies(summary -> {
            assertThat(summary.state()).isEqualTo(ArticleState.RELEASED);
            assertThat(summary.notice()).isEqualTo(SourceNotice.SOURCE_CHANGED);
            assertThat(summary.title()).isEqualTo("SYN Title");
        });
        assertThat(service.summaries(NOBODY, List.of(draft.id()))).isEmpty();
    }
}
