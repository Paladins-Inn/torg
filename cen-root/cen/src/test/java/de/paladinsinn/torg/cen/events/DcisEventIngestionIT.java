/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.events;

import de.paladinsinn.torg.cen.application.port.in.SeenArticle;
import jakarta.servlet.http.Cookie;
import de.paladinsinn.torg.cen.TestcontainersConfiguration;
import de.paladinsinn.torg.cen.application.port.in.ArticleEditorCommand;
import de.paladinsinn.torg.cen.application.port.in.ArticleEditorQuery;
import de.paladinsinn.torg.cen.application.port.in.ArticleNotFoundException;
import de.paladinsinn.torg.cen.application.port.in.ExpiryCommand;
import de.paladinsinn.torg.cen.application.port.out.ArticlePersistencePort;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.EditorCaller;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceNotice;
import de.paladinsinn.torg.cen.domain.SourceRef;
import de.paladinsinn.torg.core.events.cloudevents.CloudEventHeaders;
import de.paladinsinn.torg.core.events.cloudevents.CloudEventMapper;
import de.paladinsinn.torg.core.events.consumer.CloudEventConsumer;
import de.paladinsinn.torg.core.events.consumer.DeliveryMode;
import de.paladinsinn.torg.core.events.registry.CloudEventTypeRegistry;
import de.paladinsinn.torg.core.events.registry.EventTypeDescriptor;
import de.paladinsinn.torg.core.events.registry.RoutingKeyPattern;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;

/**
 * The ingestion of the DCIS events end to end in the local mode of {@code torg-events} (ADR-003, ADR-065): a CloudEvent
 * message passes the consumer of the subscription {@code dcis-events} with the type registry and the JSON mapping of
 * the application, the listener stores the source copy, and the drafts follow per faction. The tests cover the
 * fan-out of decision points, idempotency, updates of unedited drafts, notices of edited and released articles, the
 * expiry with the exception of decision points, that internal fields of the events never reach the database or a
 * public page, and the pseudonymisation of an operative in every state of its article and beside a parallel edit. The data is generated in the test.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class DcisEventIngestionIT {
    private static final SeenArticle DRAFT = new SeenArticle(ArticleState.DRAFT, null);
    private static final String INTERNAL = "SYN-INTERNAL-NOTE-NEVER-PUBLIC";
    private static final List<String> FACTIONS = List.of("delphi-council", "synthetic-faction", "other-faction");
    private static final EditorCaller EDITOR = new EditorCaller(null, true, Set.of());
    private static final String HERO = "SYN Hero of the Test";
    private static final String BRAVE = "SYN brave description";
    private static final ArticleVariant EDITED =
            new ArticleVariant("en", HERO + " wins", "SYN teaser", "SYN text of an editor");

    private final List<UUID> leftovers = new ArrayList<>();

    @Autowired
    private CloudEventTypeRegistry registry;

    @Autowired
    private JsonMapper json;

    @Autowired
    private ApplicationEventPublisher publisher;

    @Autowired
    private ArticlePersistencePort articles;

    @Autowired
    private ArticleEditorCommand editor;

    @Autowired
    private ArticleEditorQuery editorPages;

    @Autowired
    private PlatformTransactionManager transactions;

    @Autowired
    private ExpiryCommand expiry;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private WebApplicationContext context;

    private CloudEventConsumer consumer;

    /** What a page that is opened now shows about the article. */
    private SeenArticle seen(final UUID article) {
        return articles.findById(article).map(SeenArticle::of).orElse(DRAFT);
    }

    @BeforeEach
    void setUp() {
        CloudEventMapper mapper = new CloudEventMapper(json, registry, "/dcis", Clock.systemUTC(), UUID::randomUUID);
        consumer = new CloudEventConsumer("dcis-events", DeliveryMode.GROUP,
                List.of("dcis.note-to-operatives.#", "dcis.mission.#", "dcis.decision-point.#", "dcis.report.#",
                        "dcis.briefing.#", "dcis.operative.#", "dcis.campaign.#").stream().map(RoutingKeyPattern::new).toList(),
                mapper, registry, List.of(), List.of(), publisher, new SimpleMeterRegistry());
    }

    /** The work list of other tests counts the articles of the faction. */
    @AfterEach
    void removeLeftovers() {
        leftovers.forEach(id -> {
            jdbc.update("DELETE FROM cen_article WHERE source_id = ?", id);
            jdbc.update("DELETE FROM cen_source WHERE source_id = ?", id);
        });
    }

    private void send(final String routingKey, final UUID subject, final String data) {
        Message<byte[]> message = MessageBuilder.withPayload(data.getBytes(StandardCharsets.UTF_8))
                .setHeader(CloudEventHeaders.SPEC_VERSION, CloudEventHeaders.SPEC_VERSION_1_0)
                .setHeader(CloudEventHeaders.ID, UUID.randomUUID().toString())
                .setHeader(CloudEventHeaders.SOURCE, "/dcis")
                .setHeader(CloudEventHeaders.TYPE, "de.paladinsinn.torg." + routingKey + ".v1")
                .setHeader(CloudEventHeaders.SUBJECT, subject.toString())
                .setHeader(CloudEventHeaders.CONTENT_TYPE, CloudEventHeaders.JSON)
                .setHeader(CloudEventHeaders.ROUTING_KEY, routingKey)
                .build();
        consumer.accept(message);
    }

    private static String note(final UUID id, final int version, final String name, final String deleted) {
        return """
                {"id":"%s","version":%d,"created":"2026-12-01T10:00:00Z","modified":null,"deleted":%s,
                 "name":"%s","factions":["synthetic-faction","unknown-faction"],"description":"SYN rumour",
                 "internalNote":"%s","publishDate":"2026-12-02T10:00:00Z","start":"2026-12-02T10:00:00Z",
                 "period":"P1M","imageUrl":null}
                """.formatted(id, version, deleted == null ? "null" : "\"" + deleted + "\"", name, INTERNAL);
    }

    private List<Article> articlesOf(final SourceKind kind, final UUID id) {
        return articles.findBySource(new SourceRef(kind, id));
    }

    @Test
    void aNoteBecomesADraftOfItsListedFactionAndItsInternalNoteIsNeverStored() throws Exception {
        UUID id = UUID.randomUUID();
        send("dcis.note-to-operatives.created", id, note(id, 0, "SYN Rumour Note", null));

        assertThat(articlesOf(SourceKind.NOTE_TO_OPERATIVES, id)).singleElement().satisfies(article -> {
            assertThat(article.faction()).isEqualTo("synthetic-faction");
            assertThat(article.state()).isEqualTo(ArticleState.DRAFT);
            assertThat(article.variantFor("en")).get().extracting(resolved -> resolved.variant().text())
                    .isEqualTo("SYN rumour");
        });
        // data protection: the internal note reaches neither a source copy nor an article nor a public page
        assertThat(jdbc.queryForObject("SELECT count(*) FROM cen_source WHERE concat(name, summary, long_text,"
                + " image_url, outcome) LIKE ?", Integer.class, "%" + INTERNAL + "%")).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM cen_article_variant WHERE concat(title, teaser, text)"
                + " LIKE ?", Integer.class, "%" + INTERNAL + "%")).isZero();
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        mvc.perform(get("/").param("faction", "synthetic-faction"))
                .andExpect(content().string(containsString("SYN Rumour Note")))
                .andExpect(content().string(not(containsString(INTERNAL))))
                .andExpect(content().string(not(containsString("SYN rumour"))));
    }

    @Test
    void aDecisionPointCreatesADraftForEveryFactionThatNeverExpires() {
        UUID id = UUID.randomUUID();
        send("dcis.decision-point.created", id, """
                {"id":"%s","version":0,"created":"2026-01-01T10:00:00Z","deleted":null,"name":"SYN Point",
                 "shortDescription":"SYN short","longText":"SYN long","image":null,"earliestStart":"2026-01-01T10:00:00Z",
                 "target":"2026-02-01T10:00:00Z","factions":["delphi-council"],"rated":null,"awards":[]}
                """.formatted(id));

        assertThat(articlesOf(SourceKind.DECISION_POINT, id)).extracting(Article::faction)
                .containsExactlyInAnyOrderElementsOf(FACTIONS);
        jdbc.update("UPDATE cen_article SET modified = now() - interval '400 days' WHERE source_id = ?", id);
        expiry.expire();
        assertThat(articlesOf(SourceKind.DECISION_POINT, id)).hasSize(3);
    }

    @Test
    void repeatedAndStaleEventsChangeNothingAndChangesUpdateOrNotice() {
        UUID id = UUID.randomUUID();
        send("dcis.mission.created", id, mission(id, 1, "SYN Mission One", false, null));
        send("dcis.mission.created", id, mission(id, 1, "SYN Mission One", false, null));
        send("dcis.mission.updated", id, mission(id, 0, "SYN Mission Old", false, null));
        assertThat(articlesOf(SourceKind.MISSION, id)).hasSize(2)
                .allSatisfy(article -> assertThat(article.version()).isZero());

        Article delphi = articlesOf(SourceKind.MISSION, id).stream()
                .filter(article -> article.faction().equals("delphi-council")).findFirst().orElseThrow();
        editor.saveVariant(EDITOR, delphi.id(), seen(delphi.id()), new ArticleVariant("de", "SYN Titel", "SYN Anriss", "SYN Text"));

        send("dcis.mission.published", id, mission(id, 2, "SYN Mission Two", true, null));
        assertThat(articlesOf(SourceKind.MISSION, id)).allSatisfy(article -> {
            if (article.faction().equals("delphi-council")) {
                assertThat(article.notice()).isEqualTo(SourceNotice.SOURCE_CHANGED);
            } else {
                assertThat(article.notice()).isNull();
                assertThat(article.variantFor("en")).get().extracting(resolved -> resolved.variant().title())
                        .isEqualTo("SYN Mission Two");
            }
        });

        send("dcis.mission.deleted", id, mission(id, 3, "SYN Mission Two", true, "2026-12-20T10:00:00Z"));
        assertThat(articlesOf(SourceKind.MISSION, id)).hasSize(2)
                .allSatisfy(article -> assertThat(article.notice()).isEqualTo(SourceNotice.SOURCE_DELETED));
    }

    private static String mission(final UUID id, final int version, final String name, final boolean published,
                                  final String deleted) {
        return """
                {"id":"%s","version":%d,"created":"2026-12-01T10:00:00Z","deleted":%s,"name":"%s",
                 "description":"SYN mission text","factions":["delphi-council","synthetic-faction"],
                 "start":"2026-12-05T10:00:00Z","period":"P1M","published":%s,"driveThruUrl":"https://x.invalid",
                 "successCriteria":"%s","goodSuccessCriteria":"%s","outstandingSuccessCriteria":"%s","imageUrl":null}
                """.formatted(id, version, deleted == null ? "null" : "\"" + deleted + "\"", name, published,
                INTERNAL, INTERNAL, INTERNAL);
    }

    @Test
    void briefingsReportsAndOperativesBecomeDraftsOfTheirFaction() {
        UUID briefing = UUID.randomUUID();
        UUID report = UUID.randomUUID();
        UUID operative = UUID.randomUUID();
        UUID homeless = UUID.randomUUID();
        send("dcis.briefing.rescheduled", briefing, """
                {"id":"%s","version":0,"created":"2026-12-01T10:00:00Z","mission":"%s","faction":"other-faction",
                 "commander":"%s","commanderName":"%s","date":"2026-12-24T18:00:00Z","timeZone":"Europe/Berlin",
                 "location":"%s","maxOperatives":5,"reservedPlaces":0,"team":[],"ced":"2018-03-14"}
                """.formatted(briefing, UUID.randomUUID(), UUID.randomUUID(), INTERNAL, INTERNAL));
        send("dcis.report.registration-changed", report, """
                {"id":"%s","version":0,"created":"2026-12-01T10:00:00Z","name":"SYN Report","faction":"other-faction",
                 "commander":"%s","commanderName":"%s","date":"2026-12-24T18:00:00Z","success":"GOOD","team":[]}
                """.formatted(report, UUID.randomUUID(), INTERNAL));
        send("dcis.operative.created", operative, """
                {"id":"%s","version":0,"created":"2026-12-01T10:00:00Z","name":"SYN Hero","description":"SYN brave",
                 "xp":42,"faction":"synthetic-faction","newsConsent":true}
                """.formatted(operative));
        send("dcis.operative.updated", homeless, """
                {"id":"%s","version":0,"created":"2026-12-01T10:00:00Z","name":"SYN Nobody","faction":null}
                """.formatted(homeless));

        assertThat(articlesOf(SourceKind.BRIEFING, briefing)).singleElement()
                .satisfies(article -> assertThat(article.faction()).isEqualTo("other-faction"))
                .satisfies(article -> assertThat(article.variantFor("en")).get()
                        .extracting(resolved -> resolved.variant().title()).isEqualTo("Briefing on 2018-03-14"))
                .satisfies(article -> assertThat(article.variantFor("en")).get()
                        .extracting(resolved -> resolved.variant().text()).asString()
                        .contains("on 2018-03-14", "(real date: 2026-12-24)"));
        assertThat(articlesOf(SourceKind.REPORT, report)).singleElement()
                .satisfies(article -> assertThat(article.variantFor("en")).get()
                        .extracting(resolved -> resolved.variant().text()).asString().contains("GOOD"));
        assertThat(articlesOf(SourceKind.OPERATIVE, operative)).singleElement()
                .satisfies(article -> assertThat(article.variantFor("en")).get()
                        .extracting(resolved -> resolved.variant().teaser()).asString().contains("42 XP"));
        assertThat(articlesOf(SourceKind.OPERATIVE, homeless)).isEmpty();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM cen_source WHERE source_id = ?", Integer.class,
                homeless)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM cen_article_variant WHERE concat(title, teaser, text)"
                + " LIKE ?", Integer.class, "%" + INTERNAL + "%")).isZero();
    }

    @Test
    void uneditedDraftsExpireAndTheRegistryKnowsEveryDcisEvent() throws Exception {
        UUID id = UUID.randomUUID();
        send("dcis.report.created", id, """
                {"id":"%s","version":0,"created":"2026-12-01T10:00:00Z","name":"SYN Old Report",
                 "faction":"synthetic-faction","date":null,"success":null}
                """.formatted(id));
        jdbc.update("UPDATE cen_article SET modified = now() - interval '31 days' WHERE source_id = ?", id);

        assertThat(expiry.expire().drafts()).isGreaterThanOrEqualTo(1);
        assertThat(articlesOf(SourceKind.REPORT, id)).isEmpty();

        List<EventTypeDescriptor> received = registry.all().stream()
                .filter(descriptor -> descriptor.routingKey().startsWith("dcis.")).toList();
        assertThat(received).hasSize(29);
        assertThat(registry.all()).allSatisfy(descriptor ->
                assertThat(descriptor.type()).isEqualTo("de.paladinsinn.torg." + descriptor.routingKey() + ".v1"));
        // Besides the received DCIS events, the registry knows only the published events of the articles.
        assertThat(registry.all()).extracting(EventTypeDescriptor::routingKey)
                .filteredOn(key -> !key.startsWith("dcis.")).containsExactlyInAnyOrder("cen.article.released",
                        "cen.article.updated", "cen.article.withdrawn", "cen.article.deleted");
        for (EventTypeDescriptor descriptor : received) {
            assertThat(descriptor.javaType().getDeclaredConstructor().newInstance())
                    .isInstanceOf(DcisObjectEvent.class);
        }
    }

    private static String operative(final UUID id, final int version, final boolean pseudonymised) {
        return """
                {"id":"%s","version":%d,"created":"2026-12-01T10:00:00Z","deleted":%s,"name":"%s","description":%s,
                 "portraitUrl":%s,"xp":42,"faction":"synthetic-faction","pseudonymized":%s,"newsConsent":%s}
                """.formatted(id, version, pseudonymised ? "\"2026-12-20T10:00:00Z\"" : "null",
                pseudonymised ? pseudonym(id) : HERO, pseudonymised ? "null" : "\"" + BRAVE + "\"",
                pseudonymised ? "null" : "\"https://dcis.example.org/images/hero\"", pseudonymised,
                !pseudonymised);
    }

    private static String pseudonym(final UUID id) {
        return "pseudonym-" + id.toString().replace("-", "");
    }

    /** Creates an operative with its draft. */
    private Article heroDraft(final UUID id) {
        leftovers.add(id);
        send("dcis.operative.created", id, operative(id, 1, false));
        return hero(id);
    }

    private Article hero(final UUID id) {
        return articlesOf(SourceKind.OPERATIVE, id).getFirst();
    }

    private void pseudonymise(final UUID id) {
        send("dcis.operative.updated", id, operative(id, 2, true));
    }

    private int rowsWith(final String table, final String columns, final String key, final UUID id, final String text) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table + " WHERE " + key + " = ? AND concat(" + columns
                + ") LIKE ?", Integer.class, id, "%" + text + "%");
    }

    @Test
    void thePseudonymisationOfAnOperativeRemovesItsDataFromTheUneditedDraft() {
        UUID id = UUID.randomUUID();
        Article draft = heroDraft(id);
        assertThat(rowsWith("cen_article_variant", "title, teaser, text", "article_id", draft.id(), HERO)).isOne();
        assertThat(rowsWith("cen_article_variant", "title, teaser, text", "article_id", draft.id(), BRAVE)).isOne();

        pseudonymise(id);

        assertThat(articlesOf(SourceKind.OPERATIVE, id)).as("the consent ended, so the draft is deleted").isEmpty();
        for (String removed : List.of(HERO, BRAVE, "images/hero")) {
            assertThat(rowsWith("cen_article_variant", "title, teaser, text, title_image_alt", "article_id", draft.id(),
                    removed)).isZero();
            assertThat(rowsWith("cen_source", "name, summary, long_text, image_url", "source_id", id, removed)).isZero();
        }
        // the picker of the links finds the reactivated operative only with a new consent, by its pseudonym
        send("dcis.operative.updated", id, operative(id, 3, true).replace("\"2026-12-20T10:00:00Z\"", "null"));
        assertThat(editorPages.dcisLinks(EDITOR, pseudonym(id), 50)).isEmpty();
        send("dcis.operative.updated", id, operative(id, 4, true).replace("\"2026-12-20T10:00:00Z\"", "null")
                .replace("\"newsConsent\":false", "\"newsConsent\":true"));
        assertThat(editorPages.dcisLinks(EDITOR, HERO, 50)).noneMatch(option -> option.id().equals(id));
        assertThat(editorPages.dcisLinks(EDITOR, pseudonym(id), 50)).singleElement()
                .satisfies(option -> assertThat(option.id()).isEqualTo(id));
    }

    @Test
    void thePseudonymisationOfAnOperativeKeepsTheOtherArticlesAndNoticesThem() {
        UUID inEdit = UUID.randomUUID();
        UUID released = UUID.randomUUID();
        UUID untouched = UUID.randomUUID();
        UUID withdrawn = UUID.randomUUID();
        editor.saveVariant(EDITOR, heroDraft(inEdit).id(), DRAFT, EDITED);
        editor.saveVariant(EDITOR, heroDraft(released).id(), DRAFT, EDITED);
        editor.release(EDITOR, hero(released).id(), seen(hero(released).id()));
        editor.release(EDITOR, heroDraft(untouched).id(), DRAFT);
        editor.saveVariant(EDITOR, heroDraft(withdrawn).id(), DRAFT, EDITED);
        editor.release(EDITOR, hero(withdrawn).id(), seen(hero(withdrawn).id()));
        editor.withdraw(EDITOR, hero(withdrawn).id());

        for (UUID id : List.of(inEdit, released, untouched, withdrawn)) {
            Article before = hero(id);
            pseudonymise(id);
            Article after = hero(id);
            assertThat(after.state()).isEqualTo(before.state());
            assertThat(after.variants()).isEqualTo(before.variants());
            assertThat(after.edited()).isEqualTo(before.edited());
            assertThat(after.released()).isEqualTo(before.released());
            assertThat(after.notice()).isEqualTo(SourceNotice.SOURCE_PSEUDONYMIZED);
        }
        assertThat(List.of(hero(inEdit).state(), hero(released).state(), hero(untouched).state(),
                hero(withdrawn).state())).containsExactly(ArticleState.IN_EDIT, ArticleState.RELEASED,
                ArticleState.RELEASED, ArticleState.WITHDRAWN);
    }

    /** The event has read the draft and waits for its row while the editor saves: the text of the editor wins. */
    @Test
    void anEditorWhoSavesDuringThePseudonymisationKeepsTheTextAndGetsTheNotice() throws Exception {
        UUID id = UUID.randomUUID();
        Article draft = heroDraft(id);
        try (ExecutorService broker = Executors.newSingleThreadExecutor()) {
            Future<?> event = new TransactionTemplate(transactions).execute(editing -> {
                jdbc.queryForList("SELECT id FROM cen_article WHERE id = ? FOR UPDATE", draft.id());
                Future<?> started = broker.submit(() -> pseudonymise(id));
                Awaitility.await().atMost(Duration.ofSeconds(60)).until(() -> jdbc.queryForObject(
                        "SELECT count(*) FROM pg_stat_activity WHERE wait_event_type = 'Lock' AND query ILIKE ?",
                        Integer.class, "delete%cen_article%") == 1);
                editor.saveVariant(EDITOR, draft.id(), seen(draft.id()), EDITED);
                return started;
            });
            event.get(60, TimeUnit.SECONDS);
        }

        Article after = hero(id);
        assertThat(after.state()).isEqualTo(ArticleState.IN_EDIT);
        assertThat(after.variants()).containsOnlyKeys("en").containsValue(EDITED);
        assertThat(after.notice()).isEqualTo(SourceNotice.SOURCE_PSEUDONYMIZED);
        assertThat(rowsWith("cen_source", "name, summary, image_url", "source_id", id, HERO)).isZero();
    }

    @Test
    void anEditorWhoSavesAfterThePseudonymisationGetsAConflict() {
        UUID id = UUID.randomUUID();
        Article draft = heroDraft(id);
        pseudonymise(id);

        assertThatThrownBy(() -> editor.saveVariant(EDITOR, draft.id(), seen(draft.id()), EDITED))
                .as("the page gives the text back").isInstanceOf(ArticleNotFoundException.class);
        assertThat(articlesOf(SourceKind.OPERATIVE, id)).isEmpty();
    }

    /** The state after a take-over (ADR-041): active, with an owner and new data, but still with the pseudonym. */
    private static String takenOver(final UUID id, final int version, final String deleted) {
        return """
                {"id":"%s","version":%d,"created":"2026-12-01T10:00:00Z","deleted":%s,"name":"%s","description":"%s",
                 "portraitUrl":"https://dcis.example.org/images/hero","xp":42,"faction":"synthetic-faction",
                 "owner":"5e0e0000-0002-4000-8000-000000000009","pseudonymized":false,"newsConsent":true}
                """.formatted(id, version, deleted, pseudonym(id), BRAVE);
    }

    @Test
    void aSecondPseudonymisationRemovesTheDataThatCameUnderThePseudonym() {
        UUID draft = UUID.randomUUID();
        UUID inEdit = UUID.randomUUID();
        UUID released = UUID.randomUUID();
        for (UUID id : List.of(draft, inEdit, released)) {
            heroDraft(id);
            pseudonymise(id);
            send("dcis.operative.updated", id, operative(id, 3, true).replace("\"2026-12-20T10:00:00Z\"", "null"));
            send("dcis.operative.updated", id, takenOver(id, 4, "null"));
            assertThat(hero(id).variants().get("en").text()).contains(BRAVE);
            assertThat(hero(id).notice()).isNull();
        }
        editor.saveVariant(EDITOR, hero(inEdit).id(), seen(hero(inEdit).id()), EDITED);
        editor.release(EDITOR, hero(released).id(), seen(hero(released).id()));

        for (UUID id : List.of(draft, inEdit, released)) {
            Article before = hero(id);
            send("dcis.operative.updated", id, operative(id, 5, true));
            assertThat(rowsWith("cen_source", "name, summary, image_url", "source_id", id, BRAVE)).isZero();
            if (id.equals(draft)) {
                assertThat(articlesOf(SourceKind.OPERATIVE, id)).isEmpty();
                continue;
            }
            Article after = hero(id);
            assertThat(after.state()).isEqualTo(before.state());
            assertThat(after.notice()).isEqualTo(SourceNotice.SOURCE_PSEUDONYMIZED);
            assertThat(after.variants()).isEqualTo(before.variants());

            send("dcis.operative.updated", id, operative(id, 5, true));
            assertThat(hero(id)).isEqualTo(after);
        }
    }

    @Test
    void anOperativeWithAnOwnerKeepsItsTextUnderANameLikeAPseudonym() {
        UUID id = UUID.randomUUID();
        leftovers.add(id);
        send("dcis.operative.created", id, takenOver(id, 1, "null"));
        send("dcis.operative.deleted", id, takenOver(id, 2, "\"2026-12-20T10:00:00Z\""));

        assertThat(hero(id).variants().get("en").text()).contains(BRAVE);
        assertThat(hero(id).notice()).isEqualTo(SourceNotice.SOURCE_DELETED);
    }

    /**
     * The same player keeps the operative, reactivates it, writes a new description, and deletes it again. The events
     * name the owner all the time, and the flag stays set: neither decides about the clean-up alone.
     */
    @Test
    void aPlayerWhoKeepsTheOperativeAndDeletesItAgainLeavesNoData() {
        UUID draft = UUID.randomUUID();
        UUID released = UUID.randomUUID();
        for (UUID id : List.of(draft, released)) {
            heroDraft(id);
            send("dcis.operative.updated", id, owned(operative(id, 2, true)));
            send("dcis.operative.updated", id, flagged(takenOver(id, 3, "null")));
            assertThat(hero(id).variants().get("en").text()).contains(BRAVE);
        }
        editor.release(EDITOR, hero(released).id(), seen(hero(released).id()));

        for (UUID id : List.of(draft, released)) {
            Article before = hero(id);
            send("dcis.operative.updated", id, owned(operative(id, 4, true)));
            if (id.equals(draft)) {
                assertThat(articlesOf(SourceKind.OPERATIVE, id)).isEmpty();
                continue;
            }
            assertThat(hero(id).notice()).isEqualTo(SourceNotice.SOURCE_PSEUDONYMIZED);
            assertThat(hero(id).variants()).isEqualTo(before.variants());
        }
    }

    private static String owned(final String event) {
        return event.replace("\"xp\":42", "\"xp\":42,\"owner\":\"5e0e0000-0002-4000-8000-000000000009\"");
    }

    private static String flagged(final String event) {
        return event.replace("\"pseudonymized\":false", "\"pseudonymized\":true");
    }

    @Test
    void aReleasedArticleThatQuotesAnEmptiedDescriptionGetsTheNotice() {
        UUID id = UUID.randomUUID();
        editor.release(EDITOR, heroDraft(id).id(), DRAFT);
        send("dcis.operative.updated", id, operative(id, 2, false).replace("\"" + BRAVE + "\"", "null"));
        editor.acknowledgeNotice(EDITOR, hero(id).id(), seen(hero(id).id()));

        send("dcis.operative.updated", id, operative(id, 3, true));

        assertThat(hero(id).variants().get("en").text()).contains(BRAVE);
        assertThat(hero(id).notice()).isEqualTo(SourceNotice.SOURCE_PSEUDONYMIZED);
        editor.acknowledgeNotice(EDITOR, hero(id).id(), seen(hero(id).id()));
        send("dcis.operative.updated", id, operative(id, 3, true));
        assertThat(hero(id).notice()).isNull();
    }

    /** Operative consent withdrawal: the end of a consent, and the operatives that CEN knew before. */
    @Test
    void theEndOfAConsentRemovesTheDataAndAMissingFieldMeansNoConsent() {
        UUID id = UUID.randomUUID();
        Article draft = heroDraft(id);
        send("dcis.operative.updated", id, operative(id, 2, false).replace("\"newsConsent\":true", "\"newsConsent\":false"));
        assertThat(articles.findById(draft.id())).isEmpty();
        assertThat(rowsWith("cen_source", "name, summary, image_url, xp", "source_id", id, "4")).isZero();
        assertThat(editorPages.dcisLinks(EDITOR, HERO, 50)).noneMatch(option -> option.id().equals(id));

        send("dcis.operative.updated", id, operative(id, 1, false));
        assertThat(articlesOf(SourceKind.OPERATIVE, id)).as("an outdated repetition").isEmpty();
        send("dcis.operative.updated", id, operative(id, 3, false).replace(",\"newsConsent\":true", ""));
        assertThat(articlesOf(SourceKind.OPERATIVE, id)).as("the field is missing").isEmpty();
        send("dcis.operative.updated", id, operative(id, 4, false));
        assertThat(hero(id).isUneditedDraft()).isTrue();
    }

    @Test
    void theCampaignLeadsTheCalendarsAndDatesTheObjectsWithoutACed() throws Exception {
        jdbc.update("DELETE FROM cen_campaign");
        UUID id = UUID.randomUUID();
        leftovers.add(id);
        try {
            campaign(5, "2018-03-31");
            campaign(5, "2018-05-05");
            campaign(4, "2018-02-02");
            send("dcis.mission.created", id, mission(id, 1, "SYN Dated Mission", false, null));

            assertThat(cedOf(id)).isEqualTo("2018-03-31 true");
            MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
            for (String zone : List.of("Pacific/Kiritimati", "Pacific/Pago_Pago")) {
                mvc.perform(get("/category/briefing").param("view", "calendar").cookie(new Cookie("TORG_TZ", zone))
                                .header("Accept-Language", "en-GB"))
                        .andExpect(content().string(containsString("<caption class=\"visually-hidden\">March 2018</caption>")))
                        .andExpect(content().string(containsString("<span class=\"cen-calendar-number\">31 <span"
                                + " class=\"visually-hidden\">current day of the campaign</span>")));
            }

            Article released = articlesOf(SourceKind.MISSION, id).getFirst();
            editor.release(EDITOR, released.id(), seen(released.id()));
            send("dcis.mission.updated", id, mission(id, 1, "SYN Dated Mission", false, null)
                    .replace("\"imageUrl\"", "\"ced\":\"2018-03-05\",\"imageUrl\""));

            assertThat(cedOf(id)).isEqualTo("2018-03-05 false");
            assertThat(articlesOf(SourceKind.MISSION, id)).hasSize(2)
                    .allSatisfy(article -> assertThat(article.notice()).isNull());
        } finally {
            jdbc.update("DELETE FROM cen_campaign");
        }
    }

    private void campaign(final int version, final String ced) {
        UUID id = UUID.randomUUID();
        send("dcis.campaign.updated", id, """
                {"id":"%s","version":%d,"created":"2026-12-01T10:00:00Z","modified":null,"deleted":null,
                 "slug":"delphi-council","name":"SYN Campaign","shortDescription":null,"ced":"%s",
                 "heroFactions":["delphi-council"],"villainFactions":[]}
                """.formatted(id, version, ced));
    }

    private String cedOf(final UUID id) {
        return jdbc.queryForObject("SELECT ced || ' ' || ced_assigned FROM cen_source WHERE source_id = ?", String.class, id);
    }
}
