/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.messaging;

import de.paladinsinn.security.LibrarySyncCancelRequested;
import de.paladinsinn.security.LibrarySyncInterrupted;
import de.paladinsinn.security.LibrarySyncProperties;
import de.paladinsinn.security.LibrarySyncState;
import de.paladinsinn.torg.codex.application.port.out.ClusterEvent;
import de.paladinsinn.torg.codex.application.port.out.ClusterEventPort;
import de.paladinsinn.torg.core.events.autoconfigure.TorgEventsAutoConfiguration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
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
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

/**
 * Runs the cluster event transport against a real RabbitMQ with the permission model of the cluster: vhost, user,
 * exchange, stream queue and binding are created by an administrator (in the cluster: the Helm chart and the Messaging
 * Topology Operator); the application user has no configure permission and may only write and read
 * {@code torg-codex.*}.
 *
 * <p>The test uses a slim Spring context per "replica" (the messaging configuration with the Boot, Spring Cloud
 * Function and Stream auto-configurations it needs) instead of the whole application, which would need PostgreSQL,
 * Keycloak and the catalog data and has nothing to do with the transport. The application's {@code application.yaml}
 * and {@code application-messaging.yaml} are loaded as in production.</p>
 */
@Testcontainers
class ClusterEventMessagingIT {

    private static final String VHOST = "torganized-play";
    private static final String USER = "torg-codex";
    private static final String PASSWORD = "torg-codex-secret";
    private static final String EXCHANGE = "torg-codex.events";
    private static final String QUEUE = "torg-codex.cluster-events";

    /** The test uses AMQP and rabbitmqctl only, so the smaller image without the management plugin is enough. */
    @Container
    static final RabbitMQContainer RABBITMQ = new RabbitMQContainer("rabbitmq:4.1-alpine");

    private static ConfigurableApplicationContext replicaA;
    private static ConfigurableApplicationContext replicaB;

    @BeforeAll
    static void createTopologyLikeTheChart() throws IOException, InterruptedException {
        rabbitmqctl("add_vhost", VHOST);
        rabbitmqctl("add_user", USER, PASSWORD);
        rabbitmqctl("set_permissions", "-p", VHOST, USER, "^$", "^torg-codex\\..*", "^torg-codex\\..*");
        rabbitmqctl("set_permissions", "-p", VHOST, RABBITMQ.getAdminUsername(), ".*", ".*", ".*");

        CachingConnectionFactory admin = connectionFactory(RABBITMQ.getAdminUsername(), RABBITMQ.getAdminPassword());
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
    }

    @AfterAll
    static void closeReplicas() {
        for (ConfigurableApplicationContext replica : new ConfigurableApplicationContext[] {replicaA, replicaB}) {
            if (replica != null) {
                replica.close();
            }
        }
    }

    @Test
    void everyReplicaReceivesEveryEventAndNothingIsDeclaredByTheApplication() throws Exception {
        replicaA = replica("replica-a");
        LibrarySyncState state = new LibrarySyncState(java.util.UUID.randomUUID(),
                de.paladinsinn.drivethru.ApiKeyFingerprint.of("it-api-key"), "channel", "replica-a", 1L,
                de.paladinsinn.security.SyncStatus.RUNNING, List.of("codex-1"), "customer-1",
                java.time.Instant.parse("2026-12-15T10:00:00Z"));
        replicaA.getBean(ClusterEventPort.class).publish(state);

        // the sender receives its own event from the stream like every replica
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() ->
                assertThat(replicaA.getBean(Collector.class).events()).contains(state));

        // a replica that starts later replays the event within the replay window
        replicaB = replica("replica-b");
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() ->
                assertThat(replicaB.getBean(Collector.class).events()).contains(state));

        // events published by the second replica reach both replicas
        LibrarySyncCancelRequested cancel = new LibrarySyncCancelRequested(state.runId(), state.fingerprint(),
                java.time.Instant.parse("2026-12-15T10:01:00Z"));
        LibrarySyncInterrupted interrupted = new LibrarySyncInterrupted(state.runId(), 1L, "replica-b",
                java.time.Instant.parse("2026-12-15T10:02:00Z"));
        replicaB.getBean(ClusterEventPort.class).publish(cancel);
        replicaB.getBean(ClusterEventPort.class).publish(interrupted);
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
            assertThat(replicaA.getBean(Collector.class).events()).contains(state, cancel, interrupted);
            assertThat(replicaB.getBean(Collector.class).events()).contains(state, cancel, interrupted);
        });

        // the application declared nothing: only the queue and the exchange of the administrator exist
        String queues = rabbitmqctl("list_queues", "-p", VHOST, "--quiet", "--no-table-headers", "name");
        assertThat(queues.strip().lines()).containsExactly(QUEUE);
        String exchanges = rabbitmqctl("list_exchanges", "-p", VHOST, "--quiet", "--no-table-headers", "name");
        assertThat(exchanges.strip().lines()).filteredOn(name -> !name.isBlank() && !name.startsWith("amq."))
                .containsExactly(EXCHANGE);
    }

    @Test
    void applicationUserMayNotDeclareQueues() {
        CachingConnectionFactory application = connectionFactory(USER, PASSWORD);
        try {
            RabbitAdmin rabbitAdmin = new RabbitAdmin(application);

            assertThatThrownBy(() -> rabbitAdmin.declareQueue(new Queue("torg-codex.not-allowed")))
                    .isInstanceOf(AmqpException.class)
                    .hasStackTraceContaining("ACCESS_REFUSED");
        } finally {
            application.destroy();
        }
    }

    private static ConfigurableApplicationContext replica(final String replicaId) {
        return new SpringApplicationBuilder(ReplicaConfiguration.class)
                .web(WebApplicationType.NONE)
                .properties("spring.profiles.active=messaging",
                        "spring.application.name=" + replicaId,
                        "drivethru.library.sync.replica-id=" + replicaId,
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

    private static String rabbitmqctl(final String... args) throws IOException, InterruptedException {
        String[] command = new String[args.length + 1];
        command[0] = "rabbitmqctl";
        System.arraycopy(args, 0, command, 1, args.length);
        var result = RABBITMQ.execInContainer(command);
        assertThat(result.getExitCode())
                .as("rabbitmqctl %s: %s", String.join(" ", args), result.getStderr())
                .isZero();
        return result.getStdout();
    }

    /** One "replica": the messaging configuration plus the auto-configurations the transport needs. */
    @Configuration(proxyBeanMethods = false)
    @Import({ClusterEventMessagingConfiguration.class, ClusterEventConfiguration.class, Collector.class})
    @EnableConfigurationProperties(LibrarySyncProperties.class)
    @ImportAutoConfiguration({JacksonAutoConfiguration.class, RabbitAutoConfiguration.class,
            IntegrationAutoConfiguration.class, ContextFunctionCatalogAutoConfiguration.class,
            CloudEventsFunctionExtensionConfiguration.class,
            BindingServiceConfiguration.class, FunctionConfiguration.class, TorgEventsAutoConfiguration.class})
    static class ReplicaConfiguration {
    }

    /** Collects the local Spring events a replica receives. */
    static class Collector {

        private final List<ClusterEvent> events = new CopyOnWriteArrayList<>();

        @EventListener
        void on(final ClusterEvent event) {
            events.add(event);
        }

        List<ClusterEvent> events() {
            return events;
        }
    }
}
