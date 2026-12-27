/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.autoconfigure;

import de.paladinsinn.torg.core.events.deadletter.DeadLetterConsumer;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.mock.env.MockEnvironment;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

/** The wiring of the dead letter consumer: properties, bindings, beans. */
class DeadLetterConfigurationTest {
    private static final String[] RETRY = {
            "torg.events.enabled=true",
            "spring.application.name=sample-app",
            "torg.events.system=sample",
            "torg.events.subscriptions.sample-events.exchange=sample.events",
            "torg.events.subscriptions.sample-events.routing-keys=sample.thing.*",
            "torg.events.subscriptions.sample-events.retry.enabled=true",
            "torg.events.subscriptions.sample-events.retry.delays=PT1S,PT2S",
            "torg.events.subscriptions.plain.exchange=sample.events",
            "torg.events.subscriptions.plain.routing-keys=sample.other.*",
            "torg.events.subscriptions.cluster.delivery=broadcast",
            "torg.events.subscriptions.cluster.exchange=sample.events",
            "torg.events.subscriptions.cluster.routing-keys=sample.cluster.*",
            "torg.events.subscriptions.cluster.retry.enabled=true"};

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(TorgEventsAutoConfiguration.class))
            .withPropertyValues(RETRY)
            .withBean(StreamBridge.class, () -> mock(StreamBridge.class))
            .withBean(JsonMapper.class, () -> JsonMapper.builder().build());

    @Test
    void bindsTheNewProperties() {
        TorgEventsProperties.Retry retry = new TorgEventsProperties.Retry();
        assertThat(retry.getRequeueDelay()).isEqualTo(Duration.ofSeconds(10));
        assertThat(retry.getConfirmTimeout()).isEqualTo(Duration.ofSeconds(10));

        TorgEventsProperties properties = Binder.get(new MockEnvironment()
                        .withProperty("torg.events.subscriptions.a.retry.requeue-delay", "PT3S")
                        .withProperty("torg.events.subscriptions.a.retry.confirm-timeout", "PT4S"))
                .bind(TorgEventsProperties.PREFIX, TorgEventsProperties.class).get();

        assertThat(properties.getSubscriptions().get("a").getRetry().getRequeueDelay())
                .isEqualTo(Duration.ofSeconds(3));
        assertThat(properties.getSubscriptions().get("a").getRetry().getConfirmTimeout())
                .isEqualTo(Duration.ofSeconds(4));
    }

    @Test
    void namesTheFunctionAndTheBindingOfTheDeadLetterConsumer() {
        assertThat(TorgEventsProperties.deadLetterFunction("dcis-events")).isEqualTo("dcis-events-dlq");
        assertThat(TorgEventsProperties.deadLetterBinding("dcis-events")).isEqualTo("dcis-events-dlq-in-0");
    }

    @Test
    void readsOnlyTheDeadLetterQueueOfGroupSubscriptionsWithRetry() {
        TorgEventsProperties.Subscription group = new TorgEventsProperties.Subscription();
        assertThat(group.deadLetterEnabled()).isFalse();
        group.getRetry().setEnabled(true);
        assertThat(group.deadLetterEnabled()).isTrue();
        group.setDelivery(de.paladinsinn.torg.core.events.consumer.DeliveryMode.BROADCAST);
        assertThat(group.deadLetterEnabled()).isFalse();
    }

    @Test
    void namesTheQueuesAMessageCanComeBackThrough() {
        TorgEventsProperties.Subscription group = new TorgEventsProperties.Subscription();
        group.getRetry().setDelays(List.of(Duration.ofSeconds(1), Duration.ofSeconds(2)));
        TorgEventsProperties.Subscription broadcast = new TorgEventsProperties.Subscription();
        broadcast.setDelivery(de.paladinsinn.torg.core.events.consumer.DeliveryMode.BROADCAST);

        assertThat(group.internalRoutingKeys("s", "app")).containsExactlyInAnyOrder("app.s", "app.s.parked",
                "app.s.dlq", "app.s.retry.1", "app.s.retry.2");
        assertThat(broadcast.internalRoutingKeys("s", "app")).isEmpty();
    }

    @Test
    void rejectsASubscriptionThatClashesWithADeadLetterConsumerAndNonPositiveWaits() {
        TorgEventsProperties properties = Binder.get(new MockEnvironment()
                        .withProperty("torg.events.system", "sample")
                        .withProperty("torg.events.subscriptions.a.exchange", "e")
                        .withProperty("torg.events.subscriptions.a.routing-keys", "sample.x")
                        .withProperty("torg.events.subscriptions.a.retry.enabled", "true")
                        .withProperty("torg.events.subscriptions.a-dlq.exchange", "e")
                        .withProperty("torg.events.subscriptions.a-dlq.routing-keys", "sample.y")
                        .withProperty("torg.events.subscriptions.b.exchange", "e")
                        .withProperty("torg.events.subscriptions.b.routing-keys", "sample.z")
                        .withProperty("torg.events.subscriptions.b.retry.requeue-delay", "PT0S")
                        .withProperty("torg.events.subscriptions.c.exchange", "e")
                        .withProperty("torg.events.subscriptions.c.routing-keys", "sample.w")
                        .withProperty("torg.events.subscriptions.c.retry.confirm-timeout", "PT0S"))
                .bind(TorgEventsProperties.PREFIX, TorgEventsProperties.class).get();

        assertThatThrownBy(() -> properties.validate("app")).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("subscriptions.a-dlq clashes")
                .hasMessageContaining("subscriptions.b.retry.requeue-delay")
                .hasMessageContaining("subscriptions.c.retry.requeue-delay");
    }

    @Test
    void derivesTheBindingOfTheDeadLetterConsumerAtLowestPrecedence() {
        MockEnvironment environment = new MockEnvironment();
        for (String property : RETRY) {
            String[] pair = property.split("=", 2);
            environment.setProperty(pair[0], pair[1]);
        }
        environment.setProperty("torg.events.subscriptions.sample-events.dead-letter-queue", "own.dlq");

        new TorgEventsEnvironmentPostProcessor().postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty("spring.cloud.function.definition").split(";"))
                .containsExactlyInAnyOrder("sample-events", "sample-events-dlq", "plain", "cluster");
        String in = "spring.cloud.stream.bindings.sample-events-dlq-in-0.";
        assertThat(environment.getProperty(in + "destination")).isEqualTo("own.dlq");
        assertThat(environment.getProperty(in + "group")).isEqualTo("own.dlq");
        assertThat(environment.getProperty(in + "consumer.max-attempts")).isEqualTo("1");
        String consumer = "spring.cloud.stream.rabbit.bindings.sample-events-dlq-in-0.consumer.";
        assertThat(environment.getProperty(consumer + "bind-queue")).isEqualTo("false");
        assertThat(environment.getProperty(consumer + "declare-exchange")).isEqualTo("false");
        assertThat(environment.getProperty(consumer + "queue-name-group-only")).isEqualTo("true");
        assertThat(environment.getProperty(consumer + "auto-bind-dlq")).isEqualTo("false");
        assertThat(environment.getProperty(consumer + "acknowledge-mode")).isEqualTo("MANUAL");
        assertThat(environment.getProperty(consumer + "prefetch")).isEqualTo("1");
        assertThat(environment.getProperty("spring.cloud.stream.bindings.plain-dlq-in-0.group")).isNull();
        assertThat(environment.getProperty("spring.cloud.stream.bindings.cluster-dlq-in-0.group")).isNull();
    }

    @Test
    void letsTheApplicationOverrideTheBindingOfTheDeadLetterConsumer() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("torg.events.enabled", "true")
                .withProperty("spring.application.name", "app")
                .withProperty("torg.events.subscriptions.s.exchange", "e")
                .withProperty("torg.events.subscriptions.s.routing-keys", "x.y")
                .withProperty("torg.events.subscriptions.s.retry.enabled", "true")
                .withProperty("spring.cloud.stream.rabbit.bindings.s-dlq-in-0.consumer.prefetch", "5");

        new TorgEventsEnvironmentPostProcessor().postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty("spring.cloud.stream.rabbit.bindings.s-dlq-in-0.consumer.prefetch"))
                .isEqualTo("5");
        assertThat(environment.getProperty("spring.cloud.stream.bindings.s-dlq-in-0.group")).isEqualTo("app.s.dlq");
    }

    @Test
    void registersTheDeadLetterConsumerBeanOnlyForGroupSubscriptionsWithRetry() {
        ConnectionFactory connection = mock(ConnectionFactory.class);
        runner.withBean(ConnectionFactory.class, () -> connection)
                .withBean(MeterRegistry.class, SimpleMeterRegistry::new)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBean("sample-events-dlq")).isInstanceOf(DeadLetterConsumer.class);
                    assertThat(context).doesNotHaveBean("plain-dlq").doesNotHaveBean("cluster-dlq");
                    assertThat(context.getBeansOfType(DeadLetterConsumer.class)).hasSize(1);
                });
    }

    @Test
    void failsToStartWithoutAConnectionFactoryIfRetryIsEnabled() {
        runner.run(context -> assertThat(context).hasFailed().getFailure().rootCause()
                .hasMessageContaining("sample-events.retry.enabled needs an AMQP connection factory"));
    }

    @Test
    void usesTheQueueOfTheSubscriptionForTheNamesOfTheRoute() {
        TorgEventsProperties properties = Binder.get(new MockEnvironment()
                        .withProperty("torg.events.subscriptions.s.queue", "my.queue")
                        .withProperty("torg.events.subscriptions.s.retry.enabled", "true"))
                .bind(TorgEventsProperties.PREFIX, TorgEventsProperties.class).get();
        ObjectProvider<ConnectionFactory> connections = connections(mock(ConnectionFactory.class));
        SubscriptionConsumerFactory factory = new SubscriptionConsumerFactory(properties, null, null,
                provider(null), provider(null), event -> { }, new SimpleMeterRegistry(), connections,
                new MockEnvironment().withProperty("spring.application.name", "ignored"));

        assertThat(factory.createDeadLetterConsumer("s")).isNotNull();
    }

    @SuppressWarnings("unchecked")
    private static <T> ObjectProvider<T> provider(final T value) {
        ObjectProvider<T> provider = mock(ObjectProvider.class);
        org.mockito.Mockito.when(provider.getIfAvailable()).thenReturn(value);
        org.mockito.Mockito.when(provider.orderedStream()).thenAnswer(invocation ->
                value == null ? List.<T>of().stream() : List.of(value).stream());
        return provider;
    }

    private static ObjectProvider<ConnectionFactory> connections(final ConnectionFactory factory) {
        return provider(factory);
    }
}
