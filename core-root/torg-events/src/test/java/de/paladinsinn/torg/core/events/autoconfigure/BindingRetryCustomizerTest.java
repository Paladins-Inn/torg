/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.autoconfigure;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.stream.binder.ConsumerProperties;
import org.springframework.cloud.stream.config.BindingProperties;
import org.springframework.cloud.stream.config.BindingServiceProperties;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.mock.env.MockEnvironment;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BindingRetryCustomizerTest {
    private final MockEnvironment environment = new MockEnvironment()
            .withProperty("torg.events.subscriptions.sample-events.exchange", "e")
            .withProperty("torg.events.subscriptions.sample-events.routing-keys", "a.b")
            .withProperty("torg.events.subscriptions.second.exchange", "e")
            .withProperty("torg.events.subscriptions.second.routing-keys", "a.c");
    private final BindingRetryCustomizer customizer = new BindingRetryCustomizer(environment);

    private BindingServiceProperties bindings() {
        GenericApplicationContext context = new GenericApplicationContext();
        context.setEnvironment(environment);
        BindingServiceProperties properties = new BindingServiceProperties();
        properties.setApplicationContext(context);
        return properties;
    }

    @Test
    void makesNoExceptionRetryableOnTheBindingsOfTheSubscriptionsOnly() {
        BindingServiceProperties properties = bindings();
        BindingProperties subscription = new BindingProperties();
        subscription.setConsumer(new ConsumerProperties());
        BindingProperties unrelated = new BindingProperties();
        unrelated.setConsumer(new ConsumerProperties());
        properties.setBindings(new java.util.concurrent.ConcurrentHashMap<>(Map.of(
                "sample-events-in-0", subscription, "other-in-0", unrelated)));

        assertThat(customizer.postProcessAfterInitialization(properties, "props")).isSameAs(properties);

        assertThat(subscription.getConsumer().getRetryableExceptions()).containsOnly(Map.entry(Throwable.class, false));
        assertThat(properties.getBindingProperties("second-in-0").getConsumer().getRetryableExceptions())
                .containsOnly(Map.entry(Throwable.class, false));
        assertThat(unrelated.getConsumer().getRetryableExceptions()).isEmpty();
        assertThat(properties.getBindings()).doesNotContainKey("second-out-0");
    }

    @Test
    void createsTheConsumerPropertiesIfTheBindingHasNone() {
        BindingServiceProperties properties = bindings();
        BindingProperties subscription = new BindingProperties();
        properties.setBindings(new java.util.concurrent.ConcurrentHashMap<>(Map.of("sample-events-in-0", subscription)));

        customizer.postProcessAfterInitialization(properties, "props");

        assertThat(subscription.getConsumer().getRetryableExceptions()).containsOnly(Map.entry(Throwable.class, false));
    }

    @Test
    void leavesOtherBeansAlone() {
        Object bean = new Object();

        assertThat(customizer.postProcessAfterInitialization(bean, "bean")).isSameAs(bean);
    }

    @Test
    void doesNothingWithoutSubscriptions() {
        BindingServiceProperties properties = bindings();

        new BindingRetryCustomizer(new MockEnvironment()).postProcessAfterInitialization(properties, "props");

        assertThat(properties.getBindings()).isEmpty();
    }

    @Test
    void needsAnEnvironment() {
        assertThatThrownBy(() -> new BindingRetryCustomizer(null)).isInstanceOf(NullPointerException.class);
    }
}
