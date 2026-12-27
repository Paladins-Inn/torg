/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.autoconfigure;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

class TorgEventsEnvironmentPostProcessorTest {
    private final TorgEventsEnvironmentPostProcessor processor = new TorgEventsEnvironmentPostProcessor();

    @Test
    void runsAfterTheConfigData() {
        assertThat(processor.getOrder()).isEqualTo(Ordered.LOWEST_PRECEDENCE);
    }

    @Test
    void addsNothingWithoutTheBroker() {
        MockEnvironment environment = new MockEnvironment().withProperty("torg.events.system", "dcis");

        processor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getPropertySources().contains(TorgEventsEnvironmentPostProcessor.DEFAULTS)).isFalse();
    }

    @Test
    void derivesTheBindingsOfThePublisherAndTheSubscriptions() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("torg.events.enabled", "true")
                .withProperty("spring.application.name", "torg-codex")
                .withProperty("torg.events.system", "torg-codex")
                .withProperty("torg.events.subscriptions.dcis-events.exchange", "dcis.events")
                .withProperty("torg.events.subscriptions.dcis-events.routing-keys[0]", "dcis.#")
                .withProperty("torg.events.subscriptions.cluster-events.delivery", "broadcast")
                .withProperty("torg.events.subscriptions.cluster-events.exchange", "torg-codex.events")
                .withProperty("torg.events.subscriptions.cluster-events.queue", "torg-codex.cluster-events")
                .withProperty("torg.events.subscriptions.cluster-events.routing-keys[0]", "torg-codex.cluster.#");

        processor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty("spring.rabbitmq.dynamic")).isEqualTo("false");
        assertThat(environment.getProperty("spring.cloud.stream.output-bindings")).isEqualTo("torgEvents-out");
        assertThat(environment.getProperty("spring.cloud.stream.bindings.torgEvents-out.destination"))
                .isEqualTo("torg-codex.events");
        assertThat(environment.getProperty(
                "spring.cloud.stream.rabbit.bindings.torgEvents-out.producer.routing-key-expression"))
                .isEqualTo("headers['torg-routing-key']");
        assertThat(environment.getProperty(
                "spring.cloud.stream.rabbit.bindings.torgEvents-out.producer.declare-exchange")).isEqualTo("false");
        assertThat(environment.getProperty("spring.cloud.function.definition"))
                .isEqualTo("dcis-events;cluster-events");
        assertThat(environment.getProperty("spring.cloud.stream.bindings.dcis-events-in-0.destination"))
                .isEqualTo("dcis.events");
        assertThat(environment.getProperty("spring.cloud.stream.bindings.dcis-events-in-0.group"))
                .isEqualTo("torg-codex.dcis-events");
        assertThat(environment.getProperty("spring.cloud.stream.bindings.dcis-events-in-0.consumer.max-attempts"))
                .isEqualTo("2");
        assertThat(environment.getProperty(
                "spring.cloud.stream.bindings.dcis-events-in-0.consumer.default-retryable")).isEqualTo("false");
        String consumer = "spring.cloud.stream.rabbit.bindings.dcis-events-in-0.consumer.";
        assertThat(environment.getProperty(consumer + "bind-queue")).isEqualTo("false");
        assertThat(environment.getProperty(consumer + "declare-exchange")).isEqualTo("false");
        assertThat(environment.getProperty(consumer + "queue-name-group-only")).isEqualTo("true");
        assertThat(environment.getProperty(consumer + "auto-bind-dlq")).isEqualTo("false");
        assertThat(environment.getProperty(consumer + "requeue-rejected")).isEqualTo("false");
        assertThat(environment.getProperty(consumer + "republish-to-dlq")).isEqualTo("false");
        assertThat(environment.getProperty(consumer + "prefetch")).isEqualTo("10");
        assertThat(environment.getProperty("spring.cloud.stream.bindings.cluster-events-in-0.group"))
                .isEqualTo("torg-codex.cluster-events");
        assertThat(environment.getProperty(
                "spring.cloud.stream.rabbit.bindings.cluster-events-in-0.consumer.prefetch")).isEqualTo("100");
    }

    @Test
    void keepsTheValuesOfTheApplicationAndAppendsToItsLists() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("torg.events.enabled", "true")
                .withProperty("torg.events.system", "torg-codex")
                .withProperty("spring.cloud.function.definition", "clusterEvents;other")
                .withProperty("spring.cloud.stream.output-bindings", "cluster-events-out")
                .withProperty("spring.cloud.stream.bindings.dcis-events-in-0.group", "chart-queue")
                .withProperty("torg.events.subscriptions.dcis-events.exchange", "dcis.events")
                .withProperty("torg.events.subscriptions.dcis-events.routing-keys[0]", "dcis.#");

        processor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty("spring.cloud.function.definition"))
                .isEqualTo("clusterEvents;other;dcis-events");
        assertThat(environment.getProperty("spring.cloud.stream.output-bindings"))
                .isEqualTo("cluster-events-out;torgEvents-out");
        assertThat(environment.getProperty("spring.cloud.stream.bindings.dcis-events-in-0.group"))
                .isEqualTo("chart-queue");
    }

    @Test
    void doesNotRepeatListEntriesAndKeepsTheCommaSeparator() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("torg.events.enabled", "true")
                .withProperty("torg.events.system", "torg-codex")
                .withProperty("spring.cloud.function.definition", "a;dcis-events")
                .withProperty("spring.cloud.stream.output-bindings", "a,b")
                .withProperty("torg.events.subscriptions.dcis-events.exchange", "dcis.events")
                .withProperty("torg.events.subscriptions.dcis-events.routing-keys[0]", "dcis.#");

        processor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty("spring.cloud.function.definition")).isEqualTo("a;dcis-events");
        assertThat(environment.getProperty("spring.cloud.stream.output-bindings")).isEqualTo("a,b,torgEvents-out");
    }

    @Test
    void addsOnlyTheConnectionDefaultsWithoutSystemAndSubscriptions() {
        MockEnvironment environment = new MockEnvironment().withProperty("torg.events.system", " ");
        environment.setActiveProfiles("messaging");

        processor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty("spring.rabbitmq.dynamic")).isEqualTo("false");
        assertThat(environment.getProperty("spring.cloud.stream.output-bindings")).isNull();
        assertThat(environment.getProperty("spring.cloud.function.definition")).isNull();
        assertThat(environment.getPropertySources().contains(TorgEventsEnvironmentPostProcessor.MERGED)).isFalse();
    }

    @Test
    void replacesABlankList() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("torg.events.enabled", "true")
                .withProperty("torg.events.system", "dcis")
                .withProperty("spring.cloud.stream.output-bindings", " ");

        processor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty("spring.cloud.stream.output-bindings")).isEqualTo("torgEvents-out");
    }

    @Test
    void worksWithoutAnyEventProperties() {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("messaging");

        processor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty("spring.rabbitmq.dynamic")).isEqualTo("false");
    }

    @Test
    void conditionFollowsThePropertyBeforeTheProfile() {
        MockEnvironment profile = new MockEnvironment();
        profile.setActiveProfiles("messaging");
        MockEnvironment off = new MockEnvironment().withProperty("torg.events.enabled", "false");
        off.setActiveProfiles("messaging");

        assertThat(BrokerEventsCondition.brokerEnabled(new MockEnvironment())).isFalse();
        assertThat(BrokerEventsCondition.brokerEnabled(profile)).isTrue();
        assertThat(BrokerEventsCondition.brokerEnabled(off)).isFalse();
        assertThat(BrokerEventsCondition.brokerEnabled(new MockEnvironment()
                .withProperty("torg.events.enabled", "true"))).isTrue();
    }
}
