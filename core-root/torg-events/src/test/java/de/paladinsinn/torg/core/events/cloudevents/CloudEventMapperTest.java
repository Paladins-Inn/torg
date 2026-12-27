/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.cloudevents;

import de.paladinsinn.torg.core.events.api.CloudEventAttributes;
import de.paladinsinn.torg.core.events.fixtures.OtherUpdatedV1;
import de.paladinsinn.torg.core.events.fixtures.SampleCreatedV1;
import de.paladinsinn.torg.core.events.registry.CloudEventTypeRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageHeaders;
import org.springframework.messaging.support.MessageBuilder;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CloudEventMapperTest {
    private static final UUID EVENT_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID THING = UUID.fromString("00000000-0000-0000-0000-0000000000aa");
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-27T10:15:30.123456Z"), ZoneOffset.UTC);

    private final JsonMapper json = JsonMapper.builder().build();
    private final CloudEventTypeRegistry registry =
            new CloudEventTypeRegistry(List.of(SampleCreatedV1.class, OtherUpdatedV1.class));
    private final CloudEventMapper mapper = new CloudEventMapper(json, registry, "/sample", CLOCK, () -> EVENT_ID);

    @Test
    void writesTheBinaryContentModeWithAllAttributes() {
        Message<byte[]> message = mapper.toMessage(new SampleCreatedV1(THING, "Thing"));

        assertThat(message.getHeaders())
                .containsEntry("ce-specversion", "1.0")
                .containsEntry("ce-id", EVENT_ID.toString())
                .containsEntry("ce-source", "/sample")
                .containsEntry("ce-type", "de.paladinsinn.torg.sample.thing.created.v1")
                .containsEntry("ce-subject", THING.toString())
                .containsEntry("ce-time", "2026-12-27T10:15:30.123Z")
                .containsEntry("contentType", "application/json")
                .containsEntry("torg-routing-key", "sample.thing.created");
        assertThat(new String(message.getPayload(), StandardCharsets.UTF_8))
                .isEqualTo("{\"id\":\"" + THING + "\",\"name\":\"Thing\"}");
    }

    @Test
    void omitsTheSubjectOfEventsWithoutOne() {
        assertThat(mapper.toMessage(new OtherUpdatedV1("x")).getHeaders()).doesNotContainKey("ce-subject");
        assertThat(mapper.toMessage(new SampleCreatedV1(null, "x")).getHeaders()).doesNotContainKey("ce-subject");
    }

    @Test
    void rejectsUnregisteredEvents() {
        assertThatThrownBy(() -> mapper.toMessage("text"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("java.lang.String");
    }

    @Test
    void readsBackWhatItWrote() {
        SampleCreatedV1 event = new SampleCreatedV1(THING, "Thing");
        Message<byte[]> message = mapper.toMessage(event);

        CloudEventAttributes attributes = mapper.attributes(message.getHeaders()).orElseThrow();

        assertThat(attributes).isEqualTo(new CloudEventAttributes(EVENT_ID.toString(), "/sample",
                "de.paladinsinn.torg.sample.thing.created.v1", THING.toString(),
                OffsetDateTime.parse("2026-12-27T10:15:30.123Z"), "sample.thing.created"));
        assertThat(mapper.data(message, SampleCreatedV1.class)).isEqualTo(event);
    }

    @Test
    void prefersTheRoutingKeyOfTheBroker() {
        Map<String, Object> headers = valid();
        headers.put("torg-routing-key", "sample.thing.created");
        headers.put("amqp_receivedRoutingKey", "sample.thing.updated");

        assertThat(mapper.attributes(new MessageHeaders(headers)).orElseThrow().routingKey())
                .isEqualTo("sample.thing.updated");
    }

    @Test
    void acceptsMissingOptionalAttributes() {
        CloudEventAttributes attributes = mapper.attributes(new MessageHeaders(valid())).orElseThrow();

        assertThat(attributes.subject()).isNull();
        assertThat(attributes.time()).isNull();
        assertThat(attributes.routingKey()).isNull();
    }

    @Test
    void rejectsMessagesWithoutMandatoryAttributes() {
        assertThat(mapper.attributes(new MessageHeaders(without("ce-specversion")))).isEmpty();
        assertThat(mapper.attributes(new MessageHeaders(with("ce-specversion", "0.3")))).isEmpty();
        assertThat(mapper.attributes(new MessageHeaders(without("ce-id")))).isEmpty();
        assertThat(mapper.attributes(new MessageHeaders(with("ce-id", " ")))).isEmpty();
        assertThat(mapper.attributes(new MessageHeaders(without("ce-source")))).isEmpty();
        assertThat(mapper.attributes(new MessageHeaders(without("ce-type")))).isEmpty();
        assertThat(mapper.attributes(new MessageHeaders(with("ce-time", "yesterday")))).isEmpty();
    }

    @Test
    void failsOnUnreadableData() {
        Message<byte[]> message = MessageBuilder.withPayload("{not json".getBytes(StandardCharsets.UTF_8)).build();

        assertThatThrownBy(() -> mapper.data(message, SampleCreatedV1.class)).isInstanceOf(JacksonException.class);
    }

    @Test
    void rejectsNullCollaborators() {
        assertThatThrownBy(() -> new CloudEventMapper(null, registry, "/s", CLOCK, UUID::randomUUID))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new CloudEventMapper(json, null, "/s", CLOCK, UUID::randomUUID))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new CloudEventMapper(json, registry, null, CLOCK, UUID::randomUUID))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new CloudEventMapper(json, registry, "/s", null, UUID::randomUUID))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new CloudEventMapper(json, registry, "/s", CLOCK, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void attributesRejectNullMandatoryValues() {
        assertThatThrownBy(() -> new CloudEventAttributes(null, "s", "t", null, null, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new CloudEventAttributes("i", null, "t", null, null, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new CloudEventAttributes("i", "s", null, null, null, null))
                .isInstanceOf(NullPointerException.class);
    }

    private static Map<String, Object> valid() {
        Map<String, Object> headers = new HashMap<>();
        headers.put("ce-specversion", "1.0");
        headers.put("ce-id", "id-1");
        headers.put("ce-source", "/sample");
        headers.put("ce-type", "de.paladinsinn.torg.sample.thing.created.v1");
        return headers;
    }

    private static Map<String, Object> without(final String name) {
        Map<String, Object> headers = valid();
        headers.remove(name);
        return headers;
    }

    private static Map<String, Object> with(final String name, final String value) {
        Map<String, Object> headers = valid();
        headers.put(name, value);
        return headers;
    }
}
