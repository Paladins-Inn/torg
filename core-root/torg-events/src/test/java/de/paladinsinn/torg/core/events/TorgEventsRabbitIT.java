/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events;

import de.paladinsinn.torg.core.events.autoconfigure.TorgEventsAutoConfiguration;
import de.paladinsinn.torg.core.events.fixtures.SampleCreatedV1;
import de.paladinsinn.torg.core.events.fixtures.SamplePingV1;
import de.paladinsinn.torg.core.events.publisher.RemoteEventScope;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.integration.autoconfigure.IntegrationAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.rabbitmq.autoconfigure.RabbitAutoConfiguration;
import org.springframework.cloud.function.cloudevent.CloudEventsFunctionExtensionConfiguration;
import org.springframework.cloud.function.context.config.ContextFunctionCatalogAutoConfiguration;
import org.springframework.cloud.stream.config.BindingServiceConfiguration;
import org.springframework.cloud.stream.function.FunctionConfiguration;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.EventListener;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.rabbitmq.RabbitMQContainer;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Runs publish and consume against a real RabbitMQ with the permission model of the cluster: an administrator (in the
 * cluster: the Helm chart) creates the exchange, the quorum queue with its dead letter queue, the stream queue, and the
 * bindings; the application user has no configure permission. Two "replicas" use slim Spring contexts with the
 * auto-configurations that the transport needs.
 */
@Testcontainers
class TorgEventsRabbitIT {
    private static final String VHOST = "torganized-play";
    private static final String USER = "sample-app";
    private static final String PASSWORD = "sample-app-secret";
    private static final String EXCHANGE = "sample.events";
    private static final String GROUP_QUEUE = "sample-app.sample-events";
    private static final String DEAD_LETTER_QUEUE = GROUP_QUEUE + ".dlq";
    private static final String STREAM_QUEUE = "sample-app.cluster";

    @Container
    static final RabbitMQContainer RABBITMQ = new RabbitMQContainer("rabbitmq:4.1-alpine");

    private static CachingConnectionFactory admin;
    private static ConfigurableApplicationContext replicaA;
    private static ConfigurableApplicationContext replicaB;

    @BeforeAll
    static void createTopologyLikeTheChart() throws IOException, InterruptedException {
        rabbitmqctl("add_vhost", VHOST);
        rabbitmqctl("add_user", USER, PASSWORD);
        rabbitmqctl("set_permissions", "-p", VHOST, USER, "^$", "^sample\\..*", "^sample-app\\..*");
        rabbitmqctl("set_permissions", "-p", VHOST, RABBITMQ.getAdminUsername(), ".*", ".*", ".*");

        admin = connectionFactory(RABBITMQ.getAdminUsername(), RABBITMQ.getAdminPassword());
        RabbitAdmin rabbitAdmin = new RabbitAdmin(admin);
        TopicExchange exchange = new TopicExchange(EXCHANGE, true, false);
        Queue group = QueueBuilder.durable(GROUP_QUEUE).quorum()
                .withArgument("x-dead-letter-exchange", "")
                .withArgument("x-dead-letter-routing-key", DEAD_LETTER_QUEUE).build();
        Queue deadLetters = QueueBuilder.durable(DEAD_LETTER_QUEUE).quorum().build();
        Queue stream = QueueBuilder.durable(STREAM_QUEUE).stream().withArgument("x-max-age", "1h").build();
        rabbitAdmin.declareExchange(exchange);
        rabbitAdmin.declareQueue(group);
        rabbitAdmin.declareQueue(deadLetters);
        rabbitAdmin.declareQueue(stream);
        rabbitAdmin.declareBinding(BindingBuilder.bind(group).to(exchange).with("sample.thing.*"));
        rabbitAdmin.declareBinding(BindingBuilder.bind(stream).to(exchange).with("sample.cluster.#"));
    }

    @AfterAll
    static void closeReplicas() {
        for (ConfigurableApplicationContext replica : new ConfigurableApplicationContext[] {replicaA, replicaB}) {
            if (replica != null) {
                replica.close();
            }
        }
        admin.destroy();
    }

    @Test
    void groupDeliversOnceBroadcastDeliversToEveryReplicaAndFailuresAreDeadLettered() {
        replicaA = replica("replica-a");
        SamplePingV1 first = new SamplePingV1(1);
        replicaA.publishEvent(first);
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() ->
                assertThat(collector(replicaA).pings).contains(first));

        // a replica that starts later replays the broadcast events of the last ten minutes (stream-offset 10m)
        replicaB = replica("replica-b");
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() ->
                assertThat(collector(replicaB).pings).contains(first));

        // broadcast: every replica, the sending one included, receives every event
        SamplePingV1 second = new SamplePingV1(2);
        replicaB.publishEvent(second);
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
            assertThat(collector(replicaA).pings).contains(first, second);
            assertThat(collector(replicaB).pings).contains(first, second);
        });

        // group: the replicas compete, so each event reaches exactly one of them
        List<SampleCreatedV1> created = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            created.add(new SampleCreatedV1(UUID.randomUUID(), "thing-" + i));
        }
        created.forEach(replicaA::publishEvent);
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
            List<SampleCreatedV1> received = new ArrayList<>(collector(replicaA).created);
            received.addAll(collector(replicaB).created);
            received.removeIf(event -> !created.contains(event));
            assertThat(received).containsExactlyInAnyOrderElementsOf(created);
        });

        // an unknown type is acknowledged and skipped, a failing listener dead-letters the message
        RabbitTemplate template = new RabbitTemplate(admin);
        template.convertAndSend(EXCHANGE, "sample.thing.created", "{}".getBytes(), message -> {
            message.getMessageProperties().setHeader("ce-specversion", "1.0");
            message.getMessageProperties().setHeader("ce-id", UUID.randomUUID().toString());
            message.getMessageProperties().setHeader("ce-source", "/sample");
            message.getMessageProperties().setHeader("ce-type", "de.paladinsinn.torg.sample.thing.created.v9");
            return message;
        });
        replicaA.publishEvent(new SampleCreatedV1(UUID.randomUUID(), Collector.FAIL));
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
            assertThat(new RabbitAdmin(admin).getQueueInfo(DEAD_LETTER_QUEUE).getMessageCount()).isEqualTo(1);
            assertThat(new RabbitAdmin(admin).getQueueInfo(GROUP_QUEUE).getMessageCount()).isZero();
        });
        org.springframework.amqp.core.Message dead = template.receive(DEAD_LETTER_QUEUE, 5_000);
        assertThat(dead).isNotNull();
        assertThat(dead.getMessageProperties().getHeaders())
                .containsEntry("ce-type", "de.paladinsinn.torg.sample.thing.created.v1")
                .containsEntry("ce-source", "/sample")
                .containsKey("ce-id");
    }

    private static Collector collector(final ConfigurableApplicationContext replica) {
        return replica.getBean(Collector.class);
    }

    private static ConfigurableApplicationContext replica(final String replicaId) {
        return new SpringApplicationBuilder(ReplicaConfiguration.class)
                .web(WebApplicationType.NONE)
                .properties("spring.profiles.active=messaging",
                        "spring.application.name=sample-app",
                        "spring.cloud.stream.instance-index=" + (replicaId.endsWith("a") ? 0 : 1),
                        "torg.events.system=sample",
                        "torg.events.packages=de.paladinsinn.torg.core.events.fixtures",
                        "torg.events.subscriptions.sample-events.exchange=" + EXCHANGE,
                        "torg.events.subscriptions.sample-events.routing-keys=sample.thing.*",
                        "torg.events.subscriptions.cluster.delivery=broadcast",
                        "torg.events.subscriptions.cluster.exchange=" + EXCHANGE,
                        "torg.events.subscriptions.cluster.stream-offset=10m",
                        "torg.events.subscriptions.cluster.routing-keys=sample.cluster.#",
                        "spring.rabbitmq.host=" + RABBITMQ.getHost(),
                        "spring.rabbitmq.port=" + RABBITMQ.getAmqpPort(),
                        "spring.rabbitmq.virtual-host=" + VHOST,
                        "spring.rabbitmq.username=" + USER,
                        "spring.rabbitmq.password=" + PASSWORD)
                .run();
    }

    private static CachingConnectionFactory connectionFactory(final String username, final String password) {
        CachingConnectionFactory factory = new CachingConnectionFactory(RABBITMQ.getHost(), RABBITMQ.getAmqpPort());
        factory.setVirtualHost(VHOST);
        factory.setUsername(username);
        factory.setPassword(password);
        return factory;
    }

    private static void rabbitmqctl(final String... args) throws IOException, InterruptedException {
        String[] command = new String[args.length + 1];
        command[0] = "rabbitmqctl";
        System.arraycopy(args, 0, command, 1, args.length);
        var result = RABBITMQ.execInContainer(command);
        assertThat(result.getExitCode()).as("rabbitmqctl %s: %s", String.join(" ", args), result.getStderr())
                .isZero();
    }

    /** One "replica": torg-events plus the auto-configurations of the transport. */
    @Configuration(proxyBeanMethods = false)
    @Import(Collector.class)
    @ImportAutoConfiguration({JacksonAutoConfiguration.class, RabbitAutoConfiguration.class,
            IntegrationAutoConfiguration.class, ContextFunctionCatalogAutoConfiguration.class,
            CloudEventsFunctionExtensionConfiguration.class,
            BindingServiceConfiguration.class, FunctionConfiguration.class, TorgEventsAutoConfiguration.class})
    static class ReplicaConfiguration {
    }

    /**
     * Collects the received events (inside the remote scope; the local events of the sender are ignored) and fails on
     * a received thing named {@value #FAIL}.
     */
    static class Collector {
        static final String FAIL = "fail";
        final List<SamplePingV1> pings = new CopyOnWriteArrayList<>();
        final List<SampleCreatedV1> created = Collections.synchronizedList(new ArrayList<>());

        @EventListener
        void on(final SamplePingV1 ping) {
            if (RemoteEventScope.isActive()) {
                pings.add(ping);
            }
        }

        @EventListener
        void on(final SampleCreatedV1 event) {
            if (!RemoteEventScope.isActive()) {
                return;
            }
            if (FAIL.equals(event.name())) {
                throw new IllegalStateException("listener failed");
            }
            created.add(event);
        }
    }
}
