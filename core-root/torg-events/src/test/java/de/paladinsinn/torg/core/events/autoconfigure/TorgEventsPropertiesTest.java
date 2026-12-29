/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.autoconfigure;

import de.paladinsinn.torg.core.events.consumer.DeliveryMode;
import de.paladinsinn.torg.core.events.registry.RoutingKeyPattern;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.mock.env.MockEnvironment;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TorgEventsPropertiesTest {

    @Test
    void bindsTheContractOfTheHelmChart() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("torg.events.system", "codex")
                .withProperty("torg.events.subscriptions.dcis-events.delivery", "group")
                .withProperty("torg.events.subscriptions.dcis-events.exchange", "dcis.events")
                .withProperty("torg.events.subscriptions.dcis-events.queue", "torg-codex.dcis-events")
                .withProperty("torg.events.subscriptions.dcis-events.routing-keys[0]", "dcis.mission.*")
                .withProperty("torg.events.subscriptions.dcis-events.routing-keys[1]", "dcis.user-profile.#")
                .withProperty("torg.events.subscriptions.dcis-events.dead-letter-queue", "torg-codex.dcis-events.dlq")
                .withProperty("torg.events.subscriptions.dcis-events.retry.enabled", "true")
                .withProperty("torg.events.subscriptions.dcis-events.retry.exchange", "torg-codex.dcis-events.retry")
                .withProperty("torg.events.subscriptions.dcis-events.retry.queue-prefix",
                        "torg-codex.dcis-events.retry.")
                .withProperty("torg.events.subscriptions.dcis-events.retry.delays", "PT5S,PT26S,PT2M15S,PT11M35S,PT1H")
                .withProperty("torg.events.subscriptions.cluster-events.delivery", "broadcast")
                .withProperty("torg.events.subscriptions.cluster-events.stream-offset", "10m")
                .withProperty("torg.events.subscriptions.cluster-events.retry.parking-queue", "parked-q")
                .withProperty("torg.events.subscriptions.cluster-events.retry.parking-routing-key", "parked-key");

        TorgEventsProperties properties = Binder.get(environment)
                .bind(TorgEventsProperties.PREFIX, TorgEventsProperties.class).get();

        TorgEventsProperties.Subscription group = properties.getSubscriptions().get("dcis-events");
        assertThat(group.getDelivery()).isEqualTo(DeliveryMode.GROUP);
        assertThat(group.patterns()).extracting(RoutingKeyPattern::pattern)
                .containsExactly("dcis.mission.*", "dcis.user-profile.#");
        assertThat(group.effectiveQueue("dcis-events", "ignored")).isEqualTo("torg-codex.dcis-events");
        assertThat(group.effectiveDeadLetterQueue("dcis-events", "ignored")).isEqualTo("torg-codex.dcis-events.dlq");
        assertThat(group.getRetry().isEnabled()).isTrue();
        assertThat(group.getRetry().effectiveExchange("q")).isEqualTo("torg-codex.dcis-events.retry");
        assertThat(group.getRetry().effectiveQueuePrefix("q")).isEqualTo("torg-codex.dcis-events.retry.");
        assertThat(group.getRetry().getDelays()).isEqualTo(TorgEventsProperties.DEFAULT_RETRY_DELAYS);
        TorgEventsProperties.Subscription broadcast = properties.getSubscriptions().get("cluster-events");
        assertThat(broadcast.getDelivery()).isEqualTo(DeliveryMode.BROADCAST);
        assertThat(broadcast.getStreamOffset()).isEqualTo("10m");
        assertThat(broadcast.effectivePrefetch()).isEqualTo(100);
        assertThat(broadcast.getRetry().effectiveParkingQueue("q")).isEqualTo("parked-q");
        assertThat(broadcast.getRetry().effectiveParkingRoutingKey("q")).isEqualTo("parked-key");
    }

    @Test
    void derivesTheDefaults() {
        TorgEventsProperties properties = new TorgEventsProperties();
        properties.setSystem("dcis");
        TorgEventsProperties.Subscription subscription = new TorgEventsProperties.Subscription();

        assertThat(properties.getEnabled()).isNull();
        assertThat(properties.getPublisher().isAutoForward()).isTrue();
        assertThat(properties.effectiveSource()).isEqualTo("/dcis");
        assertThat(properties.effectiveExchange()).isEqualTo("dcis.events");
        assertThat(subscription.getDelivery()).isEqualTo(DeliveryMode.GROUP);
        assertThat(subscription.effectivePrefetch()).isEqualTo(10);
        assertThat(subscription.getStreamOffset()).isEqualTo("next");
        assertThat(subscription.getRetry().effectiveParkingQueue("dcis.codex-events"))
                .isEqualTo("dcis.codex-events.parked");
        assertThat(subscription.getRetry().effectiveParkingRoutingKey("dcis.codex-events"))
                .isEqualTo("dcis.codex-events.parked");
        subscription.setPrefetch(5);
        assertThat(subscription.effectivePrefetch()).isEqualTo(5);
        assertThat(subscription.effectiveQueue("codex-events", "dcis")).isEqualTo("dcis.codex-events");
        assertThat(subscription.effectiveDeadLetterQueue("codex-events", "dcis")).isEqualTo("dcis.codex-events.dlq");
        assertThat(subscription.getRetry().isEnabled()).isFalse();
        assertThat(subscription.getRetry().effectiveExchange("dcis.codex-events"))
                .isEqualTo("dcis.codex-events.retry");
        assertThat(subscription.getRetry().effectiveQueuePrefix("dcis.codex-events"))
                .isEqualTo("dcis.codex-events.retry.");
        assertThat(subscription.getRetry().getDelays()).containsExactly(Duration.ofSeconds(5),
                Duration.ofSeconds(26), Duration.ofSeconds(135), Duration.ofSeconds(695), Duration.ofHours(1));
    }

    @Test
    void keepsExplicitValues() {
        TorgEventsProperties properties = new TorgEventsProperties();
        properties.setSystem("torg-codex");
        properties.setSource(" /codex ");
        properties.setExchange(" torg-codex-dev.events ");
        properties.setSubscriptions(new java.util.LinkedHashMap<>());

        assertThat(properties.effectiveSource()).isEqualTo("/codex");
        assertThat(properties.effectiveExchange()).isEqualTo("torg-codex-dev.events");
        properties.setSource(" ");
        properties.setExchange(" ");
        assertThat(properties.effectiveSource()).isEqualTo("/torg-codex");
        assertThat(properties.effectiveExchange()).isEqualTo("torg-codex.events");
    }

    @Test
    void namesTheInputBindingAfterTheSubscription() {
        assertThat(TorgEventsProperties.inputBinding("dcis-events")).isEqualTo("dcis-events-in-0");
    }

    @Test
    void acceptsAValidConfiguration() {
        TorgEventsProperties properties = valid();

        assertThatCode(() -> properties.validate("app")).doesNotThrowAnyException();
    }

    @Test
    void acceptsAMissingApplicationNameWithAnExplicitQueue() {
        TorgEventsProperties properties = valid();
        properties.getSubscriptions().get("dcis-events").setQueue("q");

        assertThatCode(() -> properties.validate(null)).doesNotThrowAnyException();
        assertThatCode(() -> properties.validate(" ")).doesNotThrowAnyException();
    }

    @Test
    void checksAVeryLongNameWithoutADeepStack() {
        TorgEventsProperties properties = valid();
        String system = "a" + "-a".repeat(100_000);
        properties.setSystem(system);
        assertThatCode(() -> properties.validate("app")).doesNotThrowAnyException();

        properties.setSystem(system + "-");
        assertThatThrownBy(() -> properties.validate("app")).hasMessageContaining("torg.events.system");
    }

    @Test
    void reportsEveryProblem() {
        TorgEventsProperties properties = new TorgEventsProperties();
        properties.setSystem("Bad System");
        TorgEventsProperties.Subscription subscription = new TorgEventsProperties.Subscription();
        subscription.setRoutingKeys(new ArrayList<>(List.of("dcis.*x")));
        subscription.setPrefetch(0);
        subscription.setStreamOffset("yesterday");
        subscription.getRetry().setDelays(List.of(Duration.ZERO));
        properties.getSubscriptions().put("Bad_Name", subscription);
        TorgEventsProperties.Subscription empty = new TorgEventsProperties.Subscription();
        empty.setExchange("dcis.events");
        empty.getRetry().setDelays(List.of());
        empty.setStreamOffset(null);
        properties.getSubscriptions().put("empty", empty);

        assertThatThrownBy(() -> properties.validate(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("torg.events.system")
                .hasMessageContaining("Bad_Name: the name")
                .hasMessageContaining("Bad_Name.exchange is missing")
                .hasMessageContaining("Bad_Name.queue is missing")
                .hasMessageContaining("Bad_Name.routing-keys: Invalid routing key pattern")
                .hasMessageContaining("Bad_Name.prefetch")
                .hasMessageContaining("Bad_Name.retry.delays")
                .hasMessageContaining("Bad_Name.stream-offset")
                .hasMessageContaining("empty.routing-keys is empty")
                .hasMessageContaining("empty.retry.delays")
                .hasMessageContaining("empty.stream-offset");
    }

    @Test
    void reportsAMissingSystem() {
        TorgEventsProperties properties = new TorgEventsProperties();

        assertThatThrownBy(() -> properties.validate("app")).hasMessageContaining("torg.events.system");
    }

    private static TorgEventsProperties valid() {
        TorgEventsProperties properties = new TorgEventsProperties();
        properties.setSystem("codex");
        properties.setPackages(List.of("de.example"));
        properties.setEnabled(Boolean.TRUE);
        properties.setPublisher(new TorgEventsProperties.Publisher());
        TorgEventsProperties.Subscription subscription = new TorgEventsProperties.Subscription();
        subscription.setExchange("dcis.events");
        subscription.setRoutingKeys(List.of("dcis.#"));
        subscription.setDeadLetterQueue("dlq");
        subscription.setRetry(new TorgEventsProperties.Retry());
        properties.getSubscriptions().put("dcis-events", subscription);
        return properties;
    }
}
