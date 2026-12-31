/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.events;

import de.paladinsinn.torg.cen.TestcontainersConfiguration;
import de.paladinsinn.torg.cen.application.port.out.ArticlePersistencePort;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceRef;
import de.paladinsinn.torg.core.events.cloudevents.CloudEventHeaders;
import de.paladinsinn.torg.core.events.cloudevents.CloudEventMapper;
import de.paladinsinn.torg.core.events.consumer.CloudEventConsumer;
import de.paladinsinn.torg.core.events.consumer.DeliveryMode;
import de.paladinsinn.torg.core.events.registry.CloudEventTypeRegistry;
import de.paladinsinn.torg.core.events.registry.RoutingKeyPattern;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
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
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The debriefs end to end in the local mode of {@code torg-events} (ADR-003, ADR-065): the subscription reads
 * {@code dcis.debrief.#}, the debrief that arrives before its briefing gets its draft when the briefing arrives, the team
 * stores only the operative with a consent, and the end of the consent removes it from the database. The data is
 * generated in the test.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class DebriefIngestionIT {
    private final UUID mission = UUID.randomUUID();
    private final UUID briefing = UUID.randomUUID();
    private final UUID debrief = UUID.randomUUID();
    private final UUID hero = UUID.randomUUID();
    private final UUID shy = UUID.randomUUID();

    @Autowired
    private CloudEventTypeRegistry registry;

    @Autowired
    private JsonMapper json;

    @Autowired
    private ApplicationEventPublisher publisher;

    @Autowired
    private ArticlePersistencePort articles;

    @Autowired
    private JdbcTemplate jdbc;

    private CloudEventConsumer consumer;

    @BeforeEach
    void setUp() {
        CloudEventMapper mapper = new CloudEventMapper(json, registry, "/dcis", Clock.systemUTC(), UUID::randomUUID);
        consumer = new CloudEventConsumer("dcis-events", DeliveryMode.GROUP,
                List.of("dcis.mission.#", "dcis.briefing.#", "dcis.debrief.#", "dcis.operative.#").stream()
                        .map(RoutingKeyPattern::new).toList(),
                mapper, registry, List.of(), List.of(), publisher, new SimpleMeterRegistry());
    }

    @AfterEach
    void removeLeftovers() {
        for (UUID id : List.of(mission, briefing, debrief, hero, shy)) {
            jdbc.update("DELETE FROM cen_article WHERE source_id = ?", id);
            jdbc.update("DELETE FROM cen_source WHERE source_id = ?", id);
        }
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

    private String operative(final UUID id, final int version, final boolean consent) {
        return """
                {"id":"%s","version":%d,"created":"2026-12-01T10:00:00Z","name":"SYN Debrief Hero %s",
                 "faction":"synthetic-faction","xp":5,"pseudonymized":false,"newsConsent":%s,
                 "newsConsentDeclaration":%s}
                """.formatted(id, version, id, consent, consent ? "\"2026-12-31\"" : "null");
    }

    @Test
    void aDebriefBecomesADraftOfTheFactionOfItsBriefingWithTheConsentingTeamOnly() {
        send("dcis.operative.created", hero, operative(hero, 1, true));
        send("dcis.operative.created", shy, operative(shy, 1, false));
        send("dcis.debrief.created", debrief, """
                {"id":"%s","version":0,"created":"2026-12-20T22:00:00Z","briefing":"%s","success":"GOOD",
                 "description":"SYN debrief text","ced":"2018-04-03",
                 "team":[{"operative":"%s","description":"SYN hero text","success":"GOOD"},
                         {"operative":"%s","description":"SYN shy text","success":"SUCCESS"}]}
                """.formatted(debrief, briefing, hero, shy));
        assertThat(articles.findBySource(new SourceRef(SourceKind.DEBRIEF, debrief))).isEmpty();

        send("dcis.briefing.created", briefing, """
                {"id":"%s","version":0,"created":"2026-12-01T10:00:00Z","mission":"%s",
                 "faction":"synthetic-faction","date":"2026-12-20T18:00:00Z","commanderName":"SYN Commander",
                 "location":"SYN location","ced":"2018-04-02"}
                """.formatted(briefing, mission));
        send("dcis.mission.created", mission, """
                {"id":"%s","version":0,"created":"2026-12-01T10:00:00Z","name":"SYN Debrief Mission",
                 "description":"SYN mission","factions":["synthetic-faction"],"published":true,
                 "successCriteria":"SYN-SECRET-CRITERIA","start":"2026-12-01T10:00:00Z","period":"P1M"}
                """.formatted(mission));

        assertThat(articles.findBySource(new SourceRef(SourceKind.DEBRIEF, debrief))).singleElement()
                .extracting(Article::faction).isEqualTo("synthetic-faction");
        assertThat(jdbc.queryForObject("SELECT name FROM cen_source WHERE source_id = ?", String.class, debrief))
                .isEqualTo("SYN Debrief Mission");
        assertThat(jdbc.queryForList("SELECT operative_id FROM cen_source_team WHERE source_id = ?", UUID.class,
                debrief)).containsExactly(hero);
        assertThat(jdbc.queryForObject("SELECT parent_id FROM cen_source WHERE source_id = ?", UUID.class, briefing))
                .isEqualTo(mission);
        assertThat(jdbc.queryForObject("SELECT news_consent_declaration FROM cen_source WHERE source_id = ?",
                String.class, hero)).isEqualTo("2026-12-31");

        send("dcis.operative.updated", hero, operative(hero, 2, false));

        assertThat(jdbc.queryForObject("SELECT count(*) FROM cen_source_team WHERE operative_id = ?", Integer.class,
                hero)).isZero();
    }
}
