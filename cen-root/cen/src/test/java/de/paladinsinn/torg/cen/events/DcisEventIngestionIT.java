/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.events;

import de.paladinsinn.torg.cen.TestcontainersConfiguration;
import de.paladinsinn.torg.cen.application.port.in.ArticleEditorCommand;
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
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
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
 * expiry with the exception of decision points, and that internal fields of the events never reach the database or a
 * public page. The data is generated in the test.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class DcisEventIngestionIT {
    private static final String INTERNAL = "SYN-INTERNAL-NOTE-NEVER-PUBLIC";
    private static final List<String> FACTIONS = List.of("delphi-council", "synthetic-faction", "other-faction");
    private static final EditorCaller EDITOR = new EditorCaller(null, true, Set.of());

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
    private ExpiryCommand expiry;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private WebApplicationContext context;

    private CloudEventConsumer consumer;

    @BeforeEach
    void setUp() {
        CloudEventMapper mapper = new CloudEventMapper(json, registry, "/dcis", Clock.systemUTC(), UUID::randomUUID);
        consumer = new CloudEventConsumer("dcis-events", DeliveryMode.GROUP,
                List.of("dcis.note-to-operatives.#", "dcis.mission.#", "dcis.decision-point.#", "dcis.report.#",
                        "dcis.briefing.#", "dcis.operative.#").stream().map(RoutingKeyPattern::new).toList(),
                mapper, registry, List.of(), List.of(), publisher, new SimpleMeterRegistry());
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
        editor.saveVariant(EDITOR, delphi.id(), 0, new ArticleVariant("de", "SYN Titel", "SYN Anriss", "SYN Text"));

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
                 "location":"%s","maxOperatives":5,"reservedPlaces":0,"team":[]}
                """.formatted(briefing, UUID.randomUUID(), UUID.randomUUID(), INTERNAL, INTERNAL));
        send("dcis.report.registration-changed", report, """
                {"id":"%s","version":0,"created":"2026-12-01T10:00:00Z","name":"SYN Report","faction":"other-faction",
                 "commander":"%s","commanderName":"%s","date":"2026-12-24T18:00:00Z","success":"GOOD","team":[]}
                """.formatted(report, UUID.randomUUID(), INTERNAL));
        send("dcis.operative.created", operative, """
                {"id":"%s","version":0,"created":"2026-12-01T10:00:00Z","name":"SYN Hero","description":"SYN brave",
                 "xp":42,"faction":"synthetic-faction"}
                """.formatted(operative));
        send("dcis.operative.updated", homeless, """
                {"id":"%s","version":0,"created":"2026-12-01T10:00:00Z","name":"SYN Nobody","faction":null}
                """.formatted(homeless));

        assertThat(articlesOf(SourceKind.BRIEFING, briefing)).singleElement()
                .satisfies(article -> assertThat(article.faction()).isEqualTo("other-faction"))
                .satisfies(article -> assertThat(article.variantFor("en")).get()
                        .extracting(resolved -> resolved.variant().title()).isEqualTo("Briefing on 2026-12-24"));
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

        assertThat(registry.all()).hasSize(23).allSatisfy(descriptor -> {
            assertThat(descriptor.type()).isEqualTo("de.paladinsinn.torg." + descriptor.routingKey() + ".v1");
            assertThat(descriptor.routingKey()).startsWith("dcis.");
        });
        for (EventTypeDescriptor descriptor : registry.all()) {
            assertThat(descriptor.javaType().getDeclaredConstructor().newInstance())
                    .isInstanceOf(DcisObjectEvent.class);
        }
    }
}
