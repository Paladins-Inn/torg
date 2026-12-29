/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.messaging;

import de.paladinsinn.torg.core.events.autoconfigure.TorgEventsProperties;
import de.paladinsinn.torg.core.events.consumer.DeliveryMode;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The torg-events configuration of the cluster events keeps the topology of the former adapter: exchange
 * {@code <prefix>.events}, stream queue {@code <prefix>.cluster-events}, the routing keys {@code torg-codex.cluster.#},
 * and the replay window of the library sync as start offset (ADR-003, ADR-023).
 */
class ClusterEventSubscriptionPropertiesTest {

    @Test
    void theSubscriptionFollowsThePrefixAndTheReplayWindow() {
        run(new String[0], properties -> {
            assertThat(properties.getSystem()).isEqualTo("torg-codex");
            assertThat(properties.effectiveSource()).isEqualTo("/torg-codex");
            assertThat(properties.effectiveExchange()).isEqualTo("torg-codex.events");
            assertThat(properties.getPackages()).containsExactly("de.paladinsinn.torg.codex.messaging",
                    "de.paladinsinn.torg.codex.events");
            assertThat(properties.getPublisher().isAutoForward()).as("the events of the factions and cosms").isTrue();
            TorgEventsProperties.Subscription subscription = properties.getSubscriptions().get("cluster-events");
            assertThat(subscription.getDelivery()).isEqualTo(DeliveryMode.BROADCAST);
            assertThat(subscription.getExchange()).isEqualTo("torg-codex.events");
            assertThat(subscription.effectiveQueue("cluster-events", "torg-codex"))
                    .isEqualTo("torg-codex.cluster-events");
            assertThat(subscription.getRoutingKeys()).containsExactly("torg-codex.cluster.#");
            assertThat(subscription.getStreamOffset()).isEqualTo("40s");
            assertThat(subscription.effectivePrefetch()).isEqualTo(100);
            properties.validate("torg-codex");
        });
        run(new String[] {"torg.codex.messaging.prefix=torg-codex-dev",
                "drivethru.library.sync.replay-window=80s"}, properties -> {
            TorgEventsProperties.Subscription subscription = properties.getSubscriptions().get("cluster-events");
            assertThat(properties.effectiveExchange()).isEqualTo("torg-codex-dev.events");
            assertThat(subscription.getExchange()).isEqualTo("torg-codex-dev.events");
            assertThat(subscription.effectiveQueue("cluster-events", "torg-codex"))
                    .isEqualTo("torg-codex-dev.cluster-events");
            assertThat(subscription.getRoutingKeys()).containsExactly("torg-codex.cluster.#");
            assertThat(subscription.getStreamOffset()).isEqualTo("80s");
            properties.validate("torg-codex");
        });
    }

    private static void run(final String[] values, final Consumer<TorgEventsProperties> assertion) {
        new ApplicationContextRunner()
                .withInitializer(context ->
                        context.getEnvironment().setConversionService(new ApplicationConversionService()))
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .withPropertyValues("spring.profiles.active=messaging")
                .withPropertyValues(values)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertion.accept(Binder.get(context.getEnvironment())
                            .bind(TorgEventsProperties.PREFIX, TorgEventsProperties.class).get());
                });
    }
}
