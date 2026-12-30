/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events;

import de.paladinsinn.torg.core.events.autoconfigure.TorgEventsAutoConfiguration;
import de.paladinsinn.torg.core.events.deadletter.DeadLetterConsumer;
import de.paladinsinn.torg.core.events.expiring.SampleExpiringV1;
import de.paladinsinn.torg.core.events.publisher.RemoteEventScope;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Message;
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
import org.springframework.cloud.stream.binding.BindingsLifecycleController;
import org.springframework.cloud.stream.config.BindingServiceConfiguration;
import org.springframework.cloud.stream.function.FunctionConfiguration;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.EventListener;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.rabbitmq.RabbitMQContainer;

import java.io.IOException;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Runs the time to live of events against a real RabbitMQ with the topology of the Helm chart: the header
 * {@code amqp_expiration} becomes the AMQP property {@code expiration}, the additional headers reach the broker, a
 * message that expires in the queue of the subscription is dropped by the dead letter component, and a message whose
 * delay expires in a retry queue is still retried.
 */
@Testcontainers
class TorgEventsExpiryIT {
    private static final String VHOST = "torganized-play";
    private static final String USER = "sample-app";
    private static final String PASSWORD = "sample-app-secret";
    private static final String EXCHANGE = "sample.events";
    private static final String MAIN = "sample-app.expiring-events";
    private static final String PROBE = "sample-app.probe";
    private static final String SUBSCRIPTION = "expiring-events";

    @Container
    static final RabbitMQContainer RABBITMQ = new RabbitMQContainer("rabbitmq:4.1-alpine");

    private static CachingConnectionFactory admin;
    private static ConfigurableApplicationContext replica;

    @BeforeAll
    static void startReplicaWithTheTopologyOfTheChart() throws IOException, InterruptedException {
        rabbitmqctl("add_vhost", VHOST);
        rabbitmqctl("add_user", USER, PASSWORD);
        rabbitmqctl("set_permissions", "-p", VHOST, USER, "^$", "^sample(\\.|-app\\.).*", "^sample-app\\..*");
        rabbitmqctl("set_permissions", "-p", VHOST, RABBITMQ.getAdminUsername(), ".*", ".*", ".*");

        admin = new CachingConnectionFactory(RABBITMQ.getHost(), RABBITMQ.getAmqpPort());
        admin.setVirtualHost(VHOST);
        admin.setUsername(RABBITMQ.getAdminUsername());
        admin.setPassword(RABBITMQ.getAdminPassword());
        RabbitAdmin rabbitAdmin = new RabbitAdmin(admin);

        TopicExchange topic = new TopicExchange(EXCHANGE, true, false);
        DirectExchange retry = new DirectExchange(MAIN + ".retry", true, false);
        Queue main = QueueBuilder.durable(MAIN).quorum().deadLetterExchange("").deadLetterRoutingKey(MAIN + ".dlq")
                .build();
        Queue dead = QueueBuilder.durable(MAIN + ".dlq").quorum().build();
        Queue delayed = QueueBuilder.durable(MAIN + ".retry.1").quorum().ttl(200).deadLetterExchange("")
                .deadLetterRoutingKey(MAIN).build();
        Queue parked = QueueBuilder.durable(MAIN + ".parked").quorum().build();
        Queue probe = QueueBuilder.durable(PROBE).quorum().build();
        rabbitAdmin.declareExchange(topic);
        rabbitAdmin.declareExchange(retry);
        for (Queue queue : List.of(main, dead, delayed, parked, probe)) {
            rabbitAdmin.declareQueue(queue);
        }
        rabbitAdmin.declareBinding(BindingBuilder.bind(main).to(topic).with("sample.thing.*"));
        rabbitAdmin.declareBinding(BindingBuilder.bind(probe).to(topic).with("sample.thing.*"));
        rabbitAdmin.declareBinding(BindingBuilder.bind(delayed).to(retry).with(MAIN + ".retry.1"));
        rabbitAdmin.declareBinding(BindingBuilder.bind(parked).to(retry).with(MAIN + ".parked"));

        replica = new SpringApplicationBuilder(ReplicaConfiguration.class)
                .web(WebApplicationType.NONE)
                .properties("spring.profiles.active=messaging",
                        "spring.application.name=sample-app",
                        "torg.events.system=sample",
                        "torg.events.packages=de.paladinsinn.torg.core.events.expiring",
                        "torg.events.subscriptions." + SUBSCRIPTION + ".exchange=" + EXCHANGE,
                        "torg.events.subscriptions." + SUBSCRIPTION + ".routing-keys=sample.thing.*",
                        "torg.events.subscriptions." + SUBSCRIPTION + ".retry.enabled=true",
                        "torg.events.subscriptions." + SUBSCRIPTION + ".retry.delays=PT0.2S",
                        "spring.rabbitmq.host=" + RABBITMQ.getHost(),
                        "spring.rabbitmq.port=" + RABBITMQ.getAmqpPort(),
                        "spring.rabbitmq.virtual-host=" + VHOST,
                        "spring.rabbitmq.username=" + USER,
                        "spring.rabbitmq.password=" + PASSWORD)
                .run();
    }

    @AfterAll
    static void close() {
        if (replica != null) {
            replica.close();
        }
        admin.destroy();
    }

    @Test
    void sendsTheTimeToLiveAsTheExpirationPropertyAndTheAdditionalHeaders() {
        SampleExpiringV1 event = new SampleExpiringV1(UUID.randomUUID(), "kept", 60_000);
        replica.publishEvent(event);

        Message received = probe(event.id());
        assertThat(received).isNotNull();
        assertThat(received.getMessageProperties().getExpiration()).isEqualTo("60000");
        assertThat(received.getMessageProperties().getHeaders())
                .containsEntry("ce-catalogarea", "sample")
                .containsEntry("ce-subject", event.id().toString())
                .containsEntry("ce-type", "de.paladinsinn.torg.sample.thing.expiring.v1")
                .doesNotContainKeys("amqp_expiration", "torg-expiration", "cloudEvents:type");
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() ->
                assertThat(replica.getBean(Collector.class).received).contains(event));
    }

    @Test
    void dropsAMessageThatExpiredInTheQueueOfTheSubscription() throws IOException, InterruptedException {
        MeterRegistry meters = replica.getBean(MeterRegistry.class);
        BindingsLifecycleController bindings = replica.getBean(BindingsLifecycleController.class);
        SampleExpiringV1 event = new SampleExpiringV1(UUID.randomUUID(), "expired", 300);
        double expiredBefore = counter(meters, DeadLetterConsumer.EXPIRED, null);
        double retriedBefore = counter(meters, DeadLetterConsumer.RETRIED, "1");
        double parkedBefore = counter(meters, DeadLetterConsumer.PARKED, null);

        bindings.stop(SUBSCRIPTION + "-in-0");
        try {
            replica.publishEvent(event);
            await().atMost(Duration.ofSeconds(30)).untilAsserted(() ->
                    assertThat(counter(meters, DeadLetterConsumer.EXPIRED, null)).isEqualTo(expiredBefore + 1));
        } finally {
            bindings.start(SUBSCRIPTION + "-in-0");
        }

        assertThat(counter(meters, DeadLetterConsumer.RETRIED, "1")).isEqualTo(retriedBefore);
        assertThat(counter(meters, DeadLetterConsumer.PARKED, null)).isEqualTo(parkedBefore);
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(totals())
                .containsEntry(MAIN, 0).containsEntry(MAIN + ".dlq", 0).containsEntry(MAIN + ".retry.1", 0)
                .containsEntry(MAIN + ".parked", 0));
        assertThat(replica.getBean(Collector.class).received).doesNotContain(event);
    }

    @Test
    void retriesAFailingMessageWhoseDelayExpiredInTheRetryQueue() {
        MeterRegistry meters = replica.getBean(MeterRegistry.class);
        SampleExpiringV1 event = new SampleExpiringV1(UUID.randomUUID(), "fail", 60_000);
        double expiredBefore = counter(meters, DeadLetterConsumer.EXPIRED, null);
        double retriedBefore = counter(meters, DeadLetterConsumer.RETRIED, "1");
        double parkedBefore = counter(meters, DeadLetterConsumer.PARKED, null);

        replica.publishEvent(event);

        // rejected in the queue, retried once (the delay expires in the retry queue), rejected again, then parked
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() ->
                assertThat(counter(meters, DeadLetterConsumer.PARKED, null)).isEqualTo(parkedBefore + 1));
        assertThat(counter(meters, DeadLetterConsumer.RETRIED, "1")).isEqualTo(retriedBefore + 1);
        assertThat(counter(meters, DeadLetterConsumer.EXPIRED, null)).isEqualTo(expiredBefore);
        Message parked = new RabbitTemplate(admin).receive(MAIN + ".parked", 10_000);
        assertThat(parked).isNotNull();
        assertThat(parked.getMessageProperties().getHeaders()).containsEntry("ce-subject", event.id().toString())
                .containsEntry("ce-catalogarea", "sample");
    }

    /** Takes messages from the probe queue until the one of the thing arrives; the other tests also fill it. */
    private static Message probe(final UUID thing) {
        RabbitTemplate template = new RabbitTemplate(admin);
        long end = System.nanoTime() + Duration.ofSeconds(30).toNanos();
        while (System.nanoTime() < end) {
            Message message = template.receive(PROBE, 1_000);
            if (message != null && thing.toString().equals(message.getMessageProperties().getHeaders()
                    .get("ce-subject"))) {
                return message;
            }
        }
        return null;
    }

    private static double counter(final MeterRegistry meters, final String name, final String attempt) {
        var search = meters.find(name).tag("subscription", SUBSCRIPTION);
        if (attempt != null) {
            search = search.tag("attempt", attempt);
        }
        var counter = search.counter();
        return counter == null ? 0 : counter.count();
    }

    /** The ready and unacknowledged messages of every queue. */
    private static Map<String, Integer> totals() throws IOException, InterruptedException {
        var result = RABBITMQ.execInContainer("rabbitmqctl", "-p", VHOST, "--quiet", "list_queues", "name",
                "messages_ready", "messages_unacknowledged");
        Map<String, Integer> totals = new HashMap<>();
        for (String line : result.getStdout().split("\n")) {
            String[] columns = line.strip().split("\\s+");
            if (columns.length == 3 && columns[1].matches("\\d+")) {
                totals.put(columns[0], Integer.parseInt(columns[1]) + Integer.parseInt(columns[2]));
            }
        }
        return totals;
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
        @Bean
        MeterRegistry meterRegistry() {
            return new SimpleMeterRegistry();
        }
    }

    /** Collects the received events; a thing named {@code fail} always fails. */
    static class Collector {
        final List<SampleExpiringV1> received = new CopyOnWriteArrayList<>();

        @EventListener
        void on(final SampleExpiringV1 event) {
            if (!RemoteEventScope.isActive()) {
                return;
            }
            if ("fail".equals(event.name())) {
                throw new IllegalStateException("listener failed");
            }
            received.add(event);
        }
    }
}
