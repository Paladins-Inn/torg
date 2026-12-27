/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.autoconfigure;

import de.paladinsinn.torg.core.events.api.EventFilter;
import de.paladinsinn.torg.core.events.api.EventSender;
import de.paladinsinn.torg.core.events.consumer.CloudEventConsumer;
import de.paladinsinn.torg.core.events.consumer.ConsumerContextGuard;
import de.paladinsinn.torg.core.events.consumer.StreamOffsetCustomizer;
import de.paladinsinn.torg.core.events.fixtures.SampleCreatedV1;
import de.paladinsinn.torg.core.events.publisher.BrokerEventSender;
import de.paladinsinn.torg.core.events.publisher.LocalEventSender;
import de.paladinsinn.torg.core.events.publisher.SpringEventForwarder;
import de.paladinsinn.torg.core.events.registry.CloudEventTypeRegistry;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.listener.SimpleMessageListenerContainer;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.cloud.stream.config.ListenerContainerCustomizer;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.Message;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TorgEventsAutoConfigurationTest {
    private static final String[] BROKER = {
            "torg.events.enabled=true",
            "spring.application.name=sample-app",
            "torg.events.system=sample",
            "torg.events.packages=de.paladinsinn.torg.core.events.fixtures",
            "torg.events.subscriptions.sample-events.exchange=sample.events",
            "torg.events.subscriptions.sample-events.routing-keys=sample.thing.*",
            "torg.events.subscriptions.cluster.delivery=broadcast",
            "torg.events.subscriptions.cluster.exchange=sample.events",
            "torg.events.subscriptions.cluster.stream-offset=5m",
            "torg.events.subscriptions.cluster.routing-keys=sample.#"};

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(TorgEventsAutoConfiguration.class));

    @Test
    void keepsEventsLocalWithoutTheBroker() {
        runner.withPropertyValues("torg.events.packages=de.paladinsinn.torg.core.events.fixtures")
                .withBean(Collector.class)
                .run(context -> {
                    assertThat(context).hasSingleBean(LocalEventSender.class)
                            .doesNotHaveBean(BrokerEventSender.class)
                            .doesNotHaveBean(SpringEventForwarder.class)
                            .doesNotHaveBean(CloudEventConsumer.class);
                    assertThat(context.getBean(CloudEventTypeRegistry.class).all()).hasSize(4);
                    SampleCreatedV1 event = new SampleCreatedV1(UUID.randomUUID(), "Thing");
                    context.getBean(EventSender.class).send(event);
                    assertThat(context.getBean(Collector.class).events).containsExactly(event);
                });
    }

    @Test
    void wiresTheBrokerPartWithAConsumerPerSubscription() {
        StreamBridge bridge = mock(StreamBridge.class);
        when(bridge.send(eq(BrokerEventSender.OUTPUT_BINDING), any(Message.class))).thenReturn(true);
        runner.withPropertyValues(BROKER)
                .withBean(StreamBridge.class, () -> bridge)
                .withBean(JsonMapper.class, () -> JsonMapper.builder().build())
                .withBean(MeterRegistry.class, SimpleMeterRegistry::new)
                .withBean(EventFilter.class, () -> (subscription, attributes) -> true)
                .withBean(Collector.class)
                .run(context -> {
                    assertThat(context).hasNotFailed()
                            .hasSingleBean(BrokerEventSender.class)
                            .doesNotHaveBean(LocalEventSender.class)
                            .hasSingleBean(SpringEventForwarder.class)
                            .hasSingleBean(ConsumerContextGuard.class);
                    assertThat(context.getBean("sample-events")).isInstanceOf(CloudEventConsumer.class);
                    assertThat(context.getBean("cluster")).isInstanceOf(CloudEventConsumer.class);

                    SampleCreatedV1 event = new SampleCreatedV1(UUID.randomUUID(), "Thing");
                    context.publishEvent(event);
                    verify(bridge).send(eq(BrokerEventSender.OUTPUT_BINDING), any(Message.class));

                    @SuppressWarnings("unchecked")
                    ListenerContainerCustomizer<Object> customizer =
                            context.getBean(ListenerContainerCustomizer.class);
                    SimpleMessageListenerContainer stream = new SimpleMessageListenerContainer();
                    SimpleMessageListenerContainer group = new SimpleMessageListenerContainer();
                    customizer.configure(stream, "sample.events", "sample-app.cluster");
                    customizer.configure(group, "sample.events", "sample-app.sample-events");
                    assertThat(stream.getConsumerArguments()).containsKey(StreamOffsetCustomizer.STREAM_OFFSET);
                    assertThat(group.getConsumerArguments()).isEmpty();

                    SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("u", "p"));
                    context.getBean(ConsumerContextGuard.class).clear();
                    assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
                });
    }

    @Test
    void worksWithoutJsonMapperAndMeterRegistryAndWithoutAutoForwarding() {
        runner.withPropertyValues(BROKER)
                .withPropertyValues("torg.events.publisher.auto-forward=false")
                .withBean(StreamBridge.class, () -> mock(StreamBridge.class))
                .run(context -> assertThat(context).hasNotFailed()
                        .hasSingleBean(BrokerEventSender.class)
                        .doesNotHaveBean(SpringEventForwarder.class)
                        .hasBean("sample-events"));
    }

    @Test
    void failsOnAnInvalidConfiguration() {
        runner.withPropertyValues("torg.events.enabled=true")
                .withBean(StreamBridge.class, () -> mock(StreamBridge.class))
                .run(context -> assertThat(context).hasFailed()
                        .getFailure().rootCause().hasMessageContaining("torg.events.system"));
    }

    @Test
    void registersNoSecurityGuardWithoutSpringSecurity() {
        runner.withClassLoader(new FilteredClassLoader(SecurityContextHolder.class))
                .run(context -> assertThat(context).doesNotHaveBean(ConsumerContextGuard.class));
    }

    @Test
    void registrarDoesNothingAfterTheDefinitions() {
        new SubscriptionConsumerRegistrar(new MockEnvironment())
                .postProcessBeanFactory(mock(ConfigurableListableBeanFactory.class));
        assertThatThrownBy(() -> new SubscriptionConsumerRegistrar(null)).isInstanceOf(NullPointerException.class);
    }

    /** Collects the local Spring events. */
    static class Collector {
        final List<Object> events = new ArrayList<>();

        @EventListener
        void on(final SampleCreatedV1 event) {
            events.add(event);
        }
    }
}
