/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events;

import de.paladinsinn.torg.core.events.autoconfigure.TorgEventsAutoConfiguration;
import de.paladinsinn.torg.core.events.deadletter.DeadLetterConsumer;
import de.paladinsinn.torg.core.events.fixtures.SampleCreatedV1;
import de.paladinsinn.torg.core.events.publisher.RemoteEventScope;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;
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
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Runs the dead letter handling against a real RabbitMQ with the topology of the Helm chart: a quorum queue that
 * dead-letters to {@code <q>.dlq}, a direct retry exchange, retry queues with a short message TTL that dead-letter
 * back to {@code <q>}, and the parking queue. The application user has no configure permission.
 */
@Testcontainers
class TorgEventsDeadLetterIT {
    private static final String VHOST = "torganized-play";
    private static final String USER = "sample-app";
    private static final String PASSWORD = "sample-app-secret";
    private static final String EXCHANGE = "sample.events";
    private static final String BROKEN_EXCHANGE = "sample.broken";
    private static final String MAIN = "sample-app.retry-events";
    private static final String BROKEN = "sample-app.broken";
    private static final String OTHER = "sample-app.other";
    private static final int RETRIES = 3;

    @Container
    static final RabbitMQContainer RABBITMQ = new RabbitMQContainer("rabbitmq:4.1-alpine");

    private static CachingConnectionFactory admin;
    private static RabbitAdmin rabbitAdmin;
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
        rabbitAdmin = new RabbitAdmin(admin);

        declareSubscription(MAIN, EXCHANGE, RETRIES, true);
        declareSubscription(BROKEN, BROKEN_EXCHANGE, 0, false);
        rabbitAdmin.declareQueue(QueueBuilder.durable(OTHER).build());

        replica = new SpringApplicationBuilder(ReplicaConfiguration.class)
                .web(WebApplicationType.NONE)
                .properties("spring.profiles.active=messaging",
                        "spring.application.name=sample-app",
                        "torg.events.system=sample",
                        "torg.events.packages=de.paladinsinn.torg.core.events.fixtures",
                        "torg.events.subscriptions.retry-events.exchange=" + EXCHANGE,
                        "torg.events.subscriptions.retry-events.routing-keys=sample.thing.*",
                        "torg.events.subscriptions.retry-events.retry.enabled=true",
                        "torg.events.subscriptions.retry-events.retry.delays=PT0.2S,PT0.2S,PT0.2S",
                        "torg.events.subscriptions.broken.exchange=" + BROKEN_EXCHANGE,
                        "torg.events.subscriptions.broken.routing-keys=sample.thing.*",
                        "torg.events.subscriptions.broken.retry.enabled=true",
                        "torg.events.subscriptions.broken.retry.delays=PT0.2S",
                        "torg.events.subscriptions.broken.retry.requeue-delay=PT0.5S",
                        "spring.cloud.function.definition=other",
                        "spring.cloud.stream.bindings.other-in-0.destination=sample.other",
                        "spring.cloud.stream.bindings.other-in-0.group=" + OTHER,
                        "spring.cloud.stream.rabbit.bindings.other-in-0.consumer.bind-queue=false",
                        "spring.cloud.stream.rabbit.bindings.other-in-0.consumer.declare-exchange=false",
                        "spring.cloud.stream.rabbit.bindings.other-in-0.consumer.queue-name-group-only=true",
                        "spring.cloud.stream.rabbit.bindings.other-in-0.consumer.auto-bind-dlq=false",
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
    void retriesAFailingMessageThroughAllRetryQueuesBackToTheQueueAndFinallyParksIt() {
        Collector collector = replica.getBean(Collector.class);
        MeterRegistry meters = replica.getBean(MeterRegistry.class);

        // a message that fails until the listener recovers returns to the queue after at least one retry
        SampleCreatedV1 flaky = new SampleCreatedV1(UUID.randomUUID(), "flaky");
        replica.publishEvent(flaky);
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() ->
                assertThat(counter(meters, DeadLetterConsumer.RETRIED, "retry-events", "1")).isEqualTo(1));
        collector.healthy = true;
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> assertThat(collector.created).contains(flaky));
        collector.healthy = false;
        assertThat(counter(meters, DeadLetterConsumer.PARKED, "retry-events", null)).isZero();
        double retriedFirst = counter(meters, DeadLetterConsumer.RETRIED, "retry-events", "1");
        double retriedSecond = counter(meters, DeadLetterConsumer.RETRIED, "retry-events", "2");
        assertThat(counter(meters, DeadLetterConsumer.RETRIED, "retry-events", "3")).isZero();

        // a message that always fails goes through every retry queue and is parked afterwards
        SampleCreatedV1 failing = new SampleCreatedV1(UUID.randomUUID(), "fail");
        replica.publishEvent(failing);
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() ->
                assertThat(counter(meters, DeadLetterConsumer.PARKED, "retry-events", null)).isEqualTo(1));
        // exactly one call per delivery: the binder makes no retry in memory
        assertThat(collector.calls("fail")).isEqualTo(RETRIES + 1);
        assertThat(counter(meters, DeadLetterConsumer.RETRIED, "retry-events", "1")).isEqualTo(retriedFirst + 1);
        assertThat(counter(meters, DeadLetterConsumer.RETRIED, "retry-events", "2")).isEqualTo(retriedSecond + 1);
        assertThat(counter(meters, DeadLetterConsumer.RETRIED, "retry-events", "3")).isEqualTo(1);
        assertThat(counter(meters, DeadLetterConsumer.DROPPED, "retry-events", null)).isZero();

        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
            Map<String, Integer> totals = totals();
            assertThat(totals).containsEntry(MAIN, 0).containsEntry(MAIN + ".dlq", 0)
                    .containsEntry(MAIN + ".parked", 1);
            for (int k = 1; k <= RETRIES; k++) {
                assertThat(totals).containsEntry(MAIN + ".retry." + k, 0);
            }
        });
        Message parked = new RabbitTemplate(admin).receive(MAIN + ".parked", 5_000);
        assertThat(parked).isNotNull();
        assertThat(new String(parked.getBody(), StandardCharsets.UTF_8)).contains(failing.id().toString());
        Map<String, Object> headers = parked.getMessageProperties().getHeaders();
        assertThat(headers).containsEntry("ce-type", "de.paladinsinn.torg.sample.thing.created.v1")
                .containsEntry("ce-source", "/sample").containsEntry("ce-subject", failing.id().toString())
                .containsEntry("torg-routing-key", "sample.thing.created")
                .containsKeys("ce-id", "ce-time").doesNotContainKeys("x-death", "torg-retry-count");
        assertThat(parked.getMessageProperties().getContentType()).isEqualTo("application/json");
        assertThat(parked.getMessageProperties().getReceivedDeliveryMode().name()).isEqualTo("PERSISTENT");

        // replay 1: a shovel moves the parked message straight into the queue; it arrives with the queue name as
        // routing key, is delivered, and gets a full retry cycle again
        new RabbitTemplate(admin).send("", MAIN, parked);
        await().atMost(Duration.ofSeconds(60)).untilAsserted(() ->
                assertThat(counter(meters, DeadLetterConsumer.PARKED, "retry-events", null)).isEqualTo(2));
        assertThat(collector.calls("fail")).isEqualTo(2 * (RETRIES + 1));
        assertThat(counter(meters, DeadLetterConsumer.RETRIED, "retry-events", "3")).isEqualTo(2);

        // replay 2: publish the parked message to the exchange with the routing key of the header
        Message parkedAgain = new RabbitTemplate(admin).receive(MAIN + ".parked", 30_000);
        assertThat(parkedAgain).isNotNull();
        new RabbitTemplate(admin).send(EXCHANGE,
                (String) parkedAgain.getMessageProperties().getHeaders().get("torg-routing-key"), parkedAgain);
        await().atMost(Duration.ofSeconds(60)).untilAsserted(() ->
                assertThat(counter(meters, DeadLetterConsumer.PARKED, "retry-events", null)).isEqualTo(3));
        assertThat(collector.calls("fail")).isEqualTo(3 * (RETRIES + 1));
    }

    @Test
    void keepsAMessageInTheDeadLetterQueueWhileTheBrokerCannotRouteItAndDropsItIfParkingFails() throws IOException {
        MeterRegistry meters = replica.getBean(MeterRegistry.class);
        RabbitTemplate template = new RabbitTemplate(admin);
        template.convertAndSend(BROKEN_EXCHANGE, "sample.thing.created",
                ("{\"id\":\"" + UUID.randomUUID() + "\",\"name\":\"fail-broken\"}").getBytes(StandardCharsets.UTF_8),
                message -> {
                    message.getMessageProperties().setContentType("application/json");
                    message.getMessageProperties().setHeader("ce-specversion", "1.0");
                    message.getMessageProperties().setHeader("ce-id", UUID.randomUUID().toString());
                    message.getMessageProperties().setHeader("ce-source", "/sample");
                    message.getMessageProperties().setHeader("ce-type", "de.paladinsinn.torg.sample.thing.created.v1");
                    message.getMessageProperties().setHeader("torg-routing-key", "sample.thing.created");
                    return message;
                });

        // there is no retry queue: the broker returns every retry as unroutable, so the message stays
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() ->
                assertThat(replica.getBean(Collector.class).calls("fail-broken")).isEqualTo(1));
        int callsBefore = 1;
        await().pollDelay(Duration.ofSeconds(2)).atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            assertThat(totals()).containsEntry(BROKEN + ".dlq", 1);
            assertThat(counter(meters, DeadLetterConsumer.RETRIED, "broken", "1")).isZero();
        });

        // the retry queue appears: the message goes through the one retry, fails again, and parking is unroutable
        Queue retry = QueueBuilder.durable(BROKEN + ".retry.1").quorum().ttl(200)
                .deadLetterExchange("").deadLetterRoutingKey(BROKEN).build();
        rabbitAdmin.declareQueue(retry);
        rabbitAdmin.declareBinding(BindingBuilder.bind(retry).to(new DirectExchange(BROKEN + ".retry", true, false))
                .with(BROKEN + ".retry.1"));

        await().atMost(Duration.ofSeconds(30)).untilAsserted(() ->
                assertThat(counter(meters, DeadLetterConsumer.DROPPED, "broken", null)).isEqualTo(1));
        assertThat(counter(meters, DeadLetterConsumer.RETRIED, "broken", "1")).isEqualTo(1);
        assertThat(counter(meters, DeadLetterConsumer.PARKED, "broken", null)).isZero();
        assertThat(replica.getBean(Collector.class).calls("fail-broken")).isEqualTo(callsBefore + 1);
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(totals()).containsEntry(BROKEN + ".dlq", 0));
    }

    @Test
    void leavesTheRetryOfUnrelatedBindingsToTheBinder() {
        // the default of the binder: three attempts in memory, then the message is rejected
        new RabbitTemplate(admin).convertAndSend("", OTHER, "x".getBytes(StandardCharsets.UTF_8));

        await().atMost(Duration.ofSeconds(30)).during(Duration.ofSeconds(4)).untilAsserted(() ->
                assertThat(replica.getBean(OtherListener.class).calls.get()).isEqualTo(3));
    }

    private static double counter(final MeterRegistry meters, final String name, final String subscription,
                                  final String attempt) {
        var search = meters.find(name).tag("subscription", subscription);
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

    /** Declares what the Helm chart declares for a {@code group} subscription. */
    private static void declareSubscription(final String queue, final String exchange, final int retries,
                                            final boolean parking) {
        TopicExchange topic = new TopicExchange(exchange, true, false);
        Queue main = QueueBuilder.durable(queue).quorum().deadLetterExchange("")
                .deadLetterRoutingKey(queue + ".dlq").build();
        Queue dead = QueueBuilder.durable(queue + ".dlq").quorum().build();
        DirectExchange retry = new DirectExchange(queue + ".retry", true, false);
        rabbitAdmin.declareExchange(topic);
        rabbitAdmin.declareExchange(retry);
        rabbitAdmin.declareQueue(main);
        rabbitAdmin.declareQueue(dead);
        rabbitAdmin.declareBinding(BindingBuilder.bind(main).to(topic).with("sample.thing.*"));
        for (int k = 1; k <= retries; k++) {
            Queue delayed = QueueBuilder.durable(queue + ".retry." + k).quorum().ttl(200)
                    .deadLetterExchange("").deadLetterRoutingKey(queue).build();
            rabbitAdmin.declareQueue(delayed);
            Binding binding = BindingBuilder.bind(delayed).to(retry).with(queue + ".retry." + k);
            rabbitAdmin.declareBinding(binding);
        }
        if (parking) {
            Queue parked = QueueBuilder.durable(queue + ".parked").quorum().build();
            rabbitAdmin.declareQueue(parked);
            rabbitAdmin.declareBinding(BindingBuilder.bind(parked).to(retry).with(queue + ".parked"));
        }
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
        OtherListener other() {
            return new OtherListener();
        }

        @Bean
        MeterRegistry meterRegistry() {
            return new SimpleMeterRegistry();
        }
    }

    /** The function of an unrelated binding with the default retry of the binder; it always fails. */
    static class OtherListener implements java.util.function.Consumer<byte[]> {
        final AtomicInteger calls = new AtomicInteger();

        @Override
        public void accept(final byte[] body) {
            calls.incrementAndGet();
            throw new IllegalStateException("other failed");
        }
    }

    /**
     * Counts the calls per thing name; a thing named {@code fail...} always fails, a thing named {@code flaky} fails
     * until the test sets {@link #healthy}.
     */
    static class Collector {
        volatile boolean healthy;
        final List<SampleCreatedV1> created = new CopyOnWriteArrayList<>();
        private final Map<String, AtomicInteger> calls = new ConcurrentHashMap<>();

        int calls(final String name) {
            return calls.getOrDefault(name, new AtomicInteger()).get();
        }

        @EventListener
        void on(final SampleCreatedV1 event) {
            if (!RemoteEventScope.isActive()) {
                return;
            }
            calls.computeIfAbsent(event.name(), name -> new AtomicInteger()).incrementAndGet();
            if (event.name().startsWith("fail") || "flaky".equals(event.name()) && !healthy) {
                throw new IllegalStateException("listener failed");
            }
            created.add(event);
        }
    }
}
