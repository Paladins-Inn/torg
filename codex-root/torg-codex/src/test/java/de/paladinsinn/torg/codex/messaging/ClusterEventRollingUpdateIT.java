/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.messaging;

import de.paladinsinn.drivethru.ApiKeyFingerprint;
import de.paladinsinn.security.LibrarySyncInterrupted;
import de.paladinsinn.security.LibrarySyncState;
import de.paladinsinn.security.SyncStatus;
import de.paladinsinn.torg.codex.application.port.out.ClusterEventPort;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.listener.SimpleMessageListenerContainer;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.messaging.support.MessageBuilder;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.rabbitmq.RabbitMQContainer;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

/**
 * A rolling update runs replicas of the previous release (former format: header {@code clusterEventType}, routing
 * key {@code torg-codex.cluster.<class name>}) beside replicas of this release (CloudEvents of {@code torg-events}).
 * Both directions MUST work, and a replica of this release MUST deliver every event exactly once (ADR-003).
 */
@Testcontainers
class ClusterEventRollingUpdateIT {

    private static final String VHOST = "torganized-play";
    private static final String USER = "torg-codex";
    private static final String PASSWORD = "torg-codex-secret";
    private static final String EXCHANGE = "torg-codex.events";
    private static final String QUEUE = "torg-codex.cluster-events";

    @Container
    static final RabbitMQContainer RABBITMQ = new RabbitMQContainer("rabbitmq:4.1-alpine");

    private static ConfigurableApplicationContext replica;

    @BeforeAll
    static void createTopologyLikeTheChart() throws IOException, InterruptedException {
        rabbitmqctl("add_vhost", VHOST);
        rabbitmqctl("add_user", USER, PASSWORD);
        rabbitmqctl("set_permissions", "-p", VHOST, USER, "^$", "^torg-codex\\..*", "^torg-codex\\..*");
        rabbitmqctl("set_permissions", "-p", VHOST, RABBITMQ.getAdminUsername(), ".*", ".*", ".*");
        CachingConnectionFactory admin = admin();
        try {
            RabbitAdmin rabbitAdmin = new RabbitAdmin(admin);
            TopicExchange exchange = new TopicExchange(EXCHANGE, true, false);
            Queue queue = QueueBuilder.durable(QUEUE).stream().withArgument("x-max-age", "1h").build();
            rabbitAdmin.declareExchange(exchange);
            rabbitAdmin.declareQueue(queue);
            rabbitAdmin.declareBinding(BindingBuilder.bind(queue).to(exchange).with("torg-codex.cluster.#"));
        } finally {
            admin.destroy();
        }
        replica = new SpringApplicationBuilder(ClusterEventMessagingIT.ReplicaConfiguration.class)
                .web(WebApplicationType.NONE)
                .properties("spring.profiles.active=messaging",
                        "spring.application.name=replica-new",
                        "drivethru.library.sync.replica-id=replica-new",
                        "spring.rabbitmq.host=" + RABBITMQ.getHost(),
                        "spring.rabbitmq.port=" + RABBITMQ.getAmqpPort(),
                        "spring.rabbitmq.virtual-host=" + VHOST,
                        "spring.rabbitmq.username=" + USER,
                        "spring.rabbitmq.password=" + PASSWORD)
                .run();
    }

    @AfterAll
    static void closeReplica() {
        if (replica != null) {
            replica.close();
        }
    }

    @Test
    void aNewReplicaReadsTheFormerFormatExactlyOnce() {
        JsonMapper mapper = JsonMapper.builder().build();
        LibrarySyncState state = new LibrarySyncState(UUID.randomUUID(), ApiKeyFingerprint.of("rolling-key"),
                "channel", "replica-old", 1L, SyncStatus.RUNNING, List.of("codex-1"), "customer-1",
                Instant.parse("2026-12-27T10:00:00Z"));
        MessageProperties properties = new MessageProperties();
        properties.setHeader(ClusterEventMessaging.TYPE_HEADER, LibrarySyncState.class.getName());
        properties.setContentType("application/json");
        CachingConnectionFactory admin = admin();
        try {
            new RabbitTemplate(admin).send(EXCHANGE, "torg-codex.cluster.LibrarySyncState",
                    new Message(mapper.writeValueAsBytes(state), properties));
        } finally {
            admin.destroy();
        }

        ClusterEventMessagingIT.Collector collector = replica.getBean(ClusterEventMessagingIT.Collector.class);
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> assertThat(collector.events()).contains(state));
        await().during(Duration.ofSeconds(2)).atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                assertThat(collector.events().stream().filter(state::equals)).hasSize(1));
    }

    @Test
    void aReplicaOfThePreviousReleaseReadsTheNewFormat() {
        LibrarySyncInterrupted interrupted = new LibrarySyncInterrupted(UUID.randomUUID(), 2L, "replica-new",
                Instant.parse("2026-12-27T10:05:00Z"));
        List<Message> raw = new CopyOnWriteArrayList<>();
        CachingConnectionFactory admin = admin();
        SimpleMessageListenerContainer reader = new SimpleMessageListenerContainer(admin);
        reader.setQueueNames(QUEUE);
        reader.setPrefetchCount(100);
        reader.setConsumerArguments(Map.of("x-stream-offset", "first"));
        reader.setMessageListener(raw::add);
        reader.start();
        try {
            replica.getBean(ClusterEventPort.class).publish(interrupted);

            ClusterEventMessagingIT.Collector collector = replica.getBean(ClusterEventMessagingIT.Collector.class);
            await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
                assertThat(collector.events()).contains(interrupted);
                assertThat(sent(raw)).isNotNull();
            });
            await().during(Duration.ofSeconds(2)).atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                    assertThat(collector.events().stream().filter(interrupted::equals)).hasSize(1));

            Message message = sent(raw);
            assertThat(message.getMessageProperties().getReceivedRoutingKey())
                    .isEqualTo("torg-codex.cluster.library-sync-interrupted");
            Object legacyType = message.getMessageProperties().getHeaders().get(ClusterEventMessaging.TYPE_HEADER);
            assertThat(legacyType).hasToString(LibrarySyncInterrupted.class.getName());

            // The consumer of the previous release reads only its own header and the data.
            ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
            new ClusterEventConsumer(JsonMapper.builder().build(), publisher).accept(MessageBuilder
                    .withPayload(message.getBody())
                    .setHeader(ClusterEventMessaging.TYPE_HEADER, legacyType.toString())
                    .build());
            verify(publisher, timeout(1000)).publishEvent((Object) interrupted);
        } finally {
            reader.stop();
            admin.destroy();
        }
    }

    private static Message sent(final List<Message> raw) {
        return raw.stream()
                .filter(message -> "de.paladinsinn.torg.codex.cluster.library-sync-interrupted.v1".equals(
                        message.getMessageProperties().getHeaders().get("ce-type")))
                .findFirst().orElse(null);
    }

    private static CachingConnectionFactory admin() {
        CachingConnectionFactory factory = new CachingConnectionFactory(RABBITMQ.getHost(), RABBITMQ.getAmqpPort());
        factory.setVirtualHost(VHOST);
        factory.setUsername(RABBITMQ.getAdminUsername());
        factory.setPassword(RABBITMQ.getAdminPassword());
        return factory;
    }

    private static String rabbitmqctl(final String... args) throws IOException, InterruptedException {
        String[] command = new String[args.length + 1];
        command[0] = "rabbitmqctl";
        System.arraycopy(args, 0, command, 1, args.length);
        var result = RABBITMQ.execInContainer(command);
        assertThat(result.getExitCode()).as("rabbitmqctl %s: %s", String.join(" ", args), result.getStderr())
                .isZero();
        return result.getStdout();
    }
}
