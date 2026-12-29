/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.messaging;

import de.paladinsinn.security.LibrarySyncInterrupted;
import de.paladinsinn.torg.codex.application.port.out.ClusterEventPort;
import de.paladinsinn.torg.codex.events.CosmData;
import de.paladinsinn.torg.codex.events.CosmUpdatedV1;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.rabbitmq.RabbitMQContainer;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * The events of the factions and cosms on a real RabbitMQ with the topology of the Helm chart (ADR-003): a local Spring
 * event goes to the exchange of the Torg Codex as a CloudEvent, a queue of another system gets it by its routing key,
 * and the cluster events of the replicas stay apart: they are neither sent twice nor seen by the other system.
 */
@Testcontainers
class CatalogEventMessagingIT {
    private static final String EXCHANGE = "torg-codex.events";
    private static final String CLUSTER_QUEUE = "torg-codex.cluster-events";
    private static final String OTHER_SYSTEM = "dcis.torg-codex-events";

    @Container
    static final RabbitMQContainer RABBITMQ = new RabbitMQContainer("rabbitmq:4.1-alpine");

    @Test
    void anotherSystemReceivesTheEventsOfTheCatalogOnly() {
        CachingConnectionFactory admin = new CachingConnectionFactory(RABBITMQ.getHost(), RABBITMQ.getAmqpPort());
        admin.setUsername(RABBITMQ.getAdminUsername());
        admin.setPassword(RABBITMQ.getAdminPassword());
        RabbitAdmin rabbit = new RabbitAdmin(admin);
        TopicExchange exchange = new TopicExchange(EXCHANGE, true, false);
        Queue cluster = QueueBuilder.durable(CLUSTER_QUEUE).stream().build();
        Queue other = QueueBuilder.durable(OTHER_SYSTEM).quorum().build();
        rabbit.declareExchange(exchange);
        rabbit.declareQueue(cluster);
        rabbit.declareQueue(other);
        rabbit.declareBinding(BindingBuilder.bind(cluster).to(exchange).with("torg-codex.cluster.#"));
        rabbit.declareBinding(BindingBuilder.bind(other).to(exchange).with("torg-codex.faction.*"));
        rabbit.declareBinding(BindingBuilder.bind(other).to(exchange).with("torg-codex.cosm.*"));
        UUID cosm = UUID.randomUUID();
        LibrarySyncInterrupted interrupted = new LibrarySyncInterrupted(UUID.randomUUID(), 1L, "replica",
                Instant.parse("2026-12-29T10:00:00Z"));

        try (var replica = new SpringApplicationBuilder(ClusterEventMessagingIT.ReplicaConfiguration.class)
                .web(WebApplicationType.NONE)
                .properties("spring.profiles.active=messaging", "spring.application.name=catalog-replica",
                        "drivethru.library.sync.replica-id=catalog-replica",
                        "spring.rabbitmq.host=" + RABBITMQ.getHost(), "spring.rabbitmq.port=" + RABBITMQ.getAmqpPort(),
                        "spring.rabbitmq.username=" + RABBITMQ.getAdminUsername(),
                        "spring.rabbitmq.password=" + RABBITMQ.getAdminPassword()).run()) {
            replica.getBean(ClusterEventPort.class).publish(interrupted);
            replica.publishEvent(new CosmUpdatedV1(new CosmData(cosm, 2, "syn-cosm", "SYN Cosm")));

            Message message = new RabbitTemplate(admin).receive(OTHER_SYSTEM, 30_000);
            assertThat(message).isNotNull();
            assertThat(message.getMessageProperties().getReceivedRoutingKey()).isEqualTo("torg-codex.cosm.updated");
            assertThat(message.getMessageProperties().getHeaders())
                    .containsEntry("ce-type", "de.paladinsinn.torg.codex.cosm.updated.v1")
                    .containsEntry("ce-source", "/torg-codex").containsEntry("ce-subject", cosm.toString());
            assertThat(new String(message.getBody(), StandardCharsets.UTF_8)).isEqualTo("{\"id\":\"" + cosm
                    + "\",\"revision\":2,\"slug\":\"syn-cosm\",\"name\":\"SYN Cosm\"}");

            var collector = replica.getBean(ClusterEventMessagingIT.Collector.class);
            await().atMost(Duration.ofSeconds(30)).untilAsserted(() ->
                    assertThat(collector.events()).containsExactly(interrupted));
            await().during(Duration.ofSeconds(2)).atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                    assertThat(collector.events()).hasSize(1));
            assertThat(new RabbitTemplate(admin).receive(OTHER_SYSTEM, 1_000)).as("no second event").isNull();
        } finally {
            admin.destroy();
        }
    }
}
