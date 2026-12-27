/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.consumer;

import de.paladinsinn.torg.core.events.api.EventFilter;
import de.paladinsinn.torg.core.events.cloudevents.CloudEventMapper;
import de.paladinsinn.torg.core.events.fixtures.OtherUpdatedV1;
import de.paladinsinn.torg.core.events.fixtures.SampleCreatedV1;
import de.paladinsinn.torg.core.events.fixtures.SampleCreatedV2;
import de.paladinsinn.torg.core.events.publisher.RemoteEventScope;
import de.paladinsinn.torg.core.events.registry.CloudEventTypeRegistry;
import de.paladinsinn.torg.core.events.registry.RoutingKeyPattern;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@ExtendWith(OutputCaptureExtension.class)
class CloudEventConsumerTest {
    private static final String V1 = "de.paladinsinn.torg.sample.thing.created.v1";
    private static final SampleCreatedV1 EVENT = new SampleCreatedV1(UUID.randomUUID(), "Thing");

    /** The consumer knows only version 1. */
    private final CloudEventTypeRegistry consumerRegistry =
            new CloudEventTypeRegistry(List.of(SampleCreatedV1.class, OtherUpdatedV1.class));
    private final CloudEventTypeRegistry senderRegistry =
            new CloudEventTypeRegistry(List.of(SampleCreatedV1.class, SampleCreatedV2.class, OtherUpdatedV1.class));
    private final JsonMapper json = JsonMapper.builder().build();
    private final CloudEventMapper sending = new CloudEventMapper(json, senderRegistry, "/sample",
            Clock.systemUTC(), UUID::randomUUID);
    private final CloudEventMapper receiving = new CloudEventMapper(json, consumerRegistry, "/me",
            Clock.systemUTC(), UUID::randomUUID);
    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
    private final List<Object> published = new ArrayList<>();
    private final List<Object> contextsSeen = new ArrayList<>();
    private final List<Boolean> scopesSeen = new ArrayList<>();
    private final ApplicationEventPublisher recording = event -> {
        published.add(event);
        contextsSeen.add(SecurityContextHolder.getContext().getAuthentication());
        scopesSeen.add(RemoteEventScope.isActive());
    };
    private final ConsumerContextGuard securityGuard = SecurityContextHolder::clearContext;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void deliversAMatchingKnownEventWithAnEmptySecurityContextInsideTheRemoteScope() {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("leaked", "x"));

        consumer(DeliveryMode.GROUP, List.of("sample.thing.*"), List.of(), recording).accept(message(EVENT));

        assertThat(published).containsExactly(EVENT);
        assertThat(contextsSeen).containsOnlyNulls();
        assertThat(scopesSeen).containsExactly(true);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        assertThat(count(V1, "delivered")).isEqualTo(1.0);
    }

    @Test
    void skipsARoutingKeyOutsideOfThePatterns() {
        consumer(DeliveryMode.GROUP, List.of("sample.other.#"), List.of(), recording).accept(message(EVENT));

        assertThat(published).isEmpty();
        assertThat(count(V1, "filtered")).isEqualTo(1.0);
    }

    @Test
    void skipsAMessageWithoutRoutingKey() {
        Message<byte[]> message = MessageBuilder.fromMessage(sending.toMessage(EVENT))
                .removeHeader("torg-routing-key").build();

        consumer(DeliveryMode.GROUP, List.of("#"), List.of(), recording).accept(message);

        assertThat(published).isEmpty();
        assertThat(count(V1, "filtered")).isEqualTo(1.0);
    }

    @Test
    void appliesTheFiltersAndTreatsAThrowingFilterAsRejection() {
        List<String> seen = new ArrayList<>();
        EventFilter accepting = (subscription, attributes) -> seen.add(subscription + ":" + attributes.type());
        EventFilter rejecting = (subscription, attributes) -> false;
        EventFilter throwing = (subscription, attributes) -> {
            throw new IllegalStateException("broken filter");
        };

        consumer(DeliveryMode.GROUP, List.of("#"), List.of(accepting), recording).accept(message(EVENT));
        consumer(DeliveryMode.GROUP, List.of("#"), List.of(accepting, rejecting), recording).accept(message(EVENT));
        consumer(DeliveryMode.GROUP, List.of("#"), List.of(throwing), recording).accept(message(EVENT));

        assertThat(published).containsExactly(EVENT);
        assertThat(seen).containsOnly("sample-sub:" + V1);
        assertThat(count(V1, "filtered")).isEqualTo(2.0);
    }

    @Test
    void skipsAnUnknownTypeSuchAsANewerVersion() {
        consumer(DeliveryMode.GROUP, List.of("#"), List.of(), recording)
                .accept(message(new SampleCreatedV2(UUID.randomUUID(), "Thing", 3)));

        assertThat(published).isEmpty();
        assertThat(count("unknown", "unknown-type")).isEqualTo(1.0);
        assertThat(meters.find(CloudEventConsumer.METRIC)
                .tag("type", "de.paladinsinn.torg.sample.thing.created.v2").counter()).isNull();
    }

    @Test
    void acknowledgesAMessageWithoutCloudEventAttributes() {
        Message<byte[]> message = MessageBuilder.withPayload("{}".getBytes(StandardCharsets.UTF_8)).build();

        consumer(DeliveryMode.GROUP, List.of("#"), List.of(), recording).accept(message);

        assertThat(published).isEmpty();
        assertThat(count("unknown", "unreadable")).isEqualTo(1.0);
    }

    @Test
    void acknowledgesAPoisonMessageInsteadOfDeadLetteringIt() {
        Message<byte[]> message = MessageBuilder.withPayload("{broken".getBytes(StandardCharsets.UTF_8))
                .copyHeaders(sending.toMessage(EVENT).getHeaders()).build();

        consumer(DeliveryMode.GROUP, List.of("#"), List.of(), recording).accept(message);

        assertThat(published).isEmpty();
        assertThat(count(V1, "unreadable")).isEqualTo(1.0);
    }

    @Test
    void skipsAKnownTypeThatArrivesWithTheRoutingKeyOfAnotherEvent() {
        Message<byte[]> forged = MessageBuilder.fromMessage(message(new OtherUpdatedV1("forged")))
                .setHeader("torg-routing-key", "sample.thing.created").build();

        consumer(DeliveryMode.GROUP, List.of("sample.#"), List.of(), recording).accept(forged);

        assertThat(published).isEmpty();
        assertThat(count("de.paladinsinn.torg.other.thing.updated.v1", "filtered")).isEqualTo(1.0);
    }

    @Test
    void tagsTypesFromForeignHeadersAsUnknown() {
        Message<byte[]> foreign = MessageBuilder.fromMessage(message(EVENT))
                .setHeader("ce-type", "de.paladinsinn.torg.attacker.random.x1234.v1").build();

        consumer(DeliveryMode.GROUP, List.of("sample.other.#"), List.of(), recording).accept(foreign);

        assertThat(count("unknown", "filtered")).isEqualTo(1.0);
        assertThat(meters.find(CloudEventConsumer.METRIC)
                .tag("type", "de.paladinsinn.torg.attacker.random.x1234.v1").counter()).isNull();
    }

    @Test
    void keepsTheMessageOfAListenerExceptionOutOfTheExceptionAndTheLog(final CapturedOutput output) {
        IllegalStateException failure = new IllegalStateException("personal data of Jane Example");
        ApplicationEventPublisher failing = event -> {
            throw failure;
        };
        CloudEventConsumer consumer = consumer(DeliveryMode.GROUP, List.of("#"), List.of(), failing);
        Message<byte[]> message = message(EVENT);

        assertThatThrownBy(() -> consumer.accept(message))
                .isInstanceOf(EventDeliveryException.class)
                .hasNoCause()
                .hasMessageContaining(message.getHeaders().get("ce-id").toString())
                .hasMessageContaining(V1)
                .hasMessageContaining(IllegalStateException.class.getName())
                .hasMessageNotContaining("Jane Example")
                .satisfies(thrown -> assertThat(thrown.getStackTrace()).isEqualTo(failure.getStackTrace()));
        assertThat(output.getAll()).contains("Event listener failed").doesNotContain("Jane Example");
    }

    @Test
    void rejectsAFailedEventOfAGroupSubscriptionSoThatTheBrokerDeadLettersIt() {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("leaked", "x"));
        ApplicationEventPublisher failing = event -> {
            SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("listener", "x"));
            throw new IllegalStateException("listener failed");
        };

        CloudEventConsumer consumer = consumer(DeliveryMode.GROUP, List.of("#"), List.of(), failing);
        Message<byte[]> message = message(EVENT);

        assertThatThrownBy(() -> consumer.accept(message))
                .isInstanceOf(EventDeliveryException.class)
                .hasNoCause()
                .hasMessageContaining(V1);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        assertThat(RemoteEventScope.isActive()).isFalse();
        assertThat(count(V1, "failed")).isEqualTo(1.0);
    }

    @Test
    void acknowledgesAFailedEventOfABroadcastSubscription() {
        ApplicationEventPublisher failing = event -> {
            throw new IllegalStateException("listener failed");
        };

        consumer(DeliveryMode.BROADCAST, List.of("#"), List.of(), failing).accept(message(EVENT));

        assertThat(count(V1, "failed")).isEqualTo(1.0);
    }

    @Test
    void rejectsNullCollaborators() {
        assertThatThrownBy(() -> new CloudEventConsumer(null, DeliveryMode.GROUP, List.of(), receiving,
                consumerRegistry, List.of(), List.of(), recording, meters)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new CloudEventConsumer("s", null, List.of(), receiving,
                consumerRegistry, List.of(), List.of(), recording, meters)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new CloudEventConsumer("s", DeliveryMode.GROUP, List.of(), null,
                consumerRegistry, List.of(), List.of(), recording, meters)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new CloudEventConsumer("s", DeliveryMode.GROUP, List.of(), receiving,
                null, List.of(), List.of(), recording, meters)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new CloudEventConsumer("s", DeliveryMode.GROUP, List.of(), receiving,
                consumerRegistry, List.of(), List.of(), null, meters)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new CloudEventConsumer("s", DeliveryMode.GROUP, List.of(), receiving,
                consumerRegistry, List.of(), List.of(), recording, null)).isInstanceOf(NullPointerException.class);
    }

    private CloudEventConsumer consumer(final DeliveryMode mode, final List<String> patterns,
                                        final List<EventFilter> filters, final ApplicationEventPublisher publisher) {
        return new CloudEventConsumer("sample-sub", mode, patterns.stream().map(RoutingKeyPattern::new).toList(),
                receiving, consumerRegistry, filters, List.of(securityGuard), publisher, meters);
    }

    private Message<byte[]> message(final Object event) {
        return sending.toMessage(event);
    }

    private double count(final String type, final String outcome) {
        return meters.counter(CloudEventConsumer.METRIC, "subscription", "sample-sub", "type", type,
                "outcome", outcome).count();
    }
}
