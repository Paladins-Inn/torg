/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.registry;

import de.paladinsinn.torg.core.events.api.CloudEventType;
import de.paladinsinn.torg.core.events.fixtures.AbstractSampleEvent;
import de.paladinsinn.torg.core.events.fixtures.OtherUpdatedV1;
import de.paladinsinn.torg.core.events.fixtures.SampleCreatedV1;
import de.paladinsinn.torg.core.events.fixtures.SampleCreatedV2;
import de.paladinsinn.torg.core.events.fixtures.SamplePingV1;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CloudEventTypeRegistryTest {

    /** The pattern before the change to possessive repetitions; it needs a stack as deep as the input is long. */
    private static final Pattern PREVIOUS = Pattern.compile(
            "de\\.paladinsinn\\.torg\\.[a-z0-9-]+\\.[a-z0-9-]+(\\.[a-z0-9-]+)+\\.v[1-9][0-9]*");

    @ParameterizedTest
    @ValueSource(strings = {"sample.thing.created.v2", "sample.thing.created", "sample.thing.v1", "sample.v1", "v1",
        "sample.thing.v1.v2", "sample.thing.a.v1.v2.v3", "sample.thing.created.v0", "sample.thing.created.v10",
        "sample.thing.created.v1x", "sample.thing.created.v1.", "sample.thing.created.v1\n", "sample..created.v1",
        "sample.thing.vote-1.v1", "sample.thing.Created.v1", "sample.thing.created.x.y.v12"})
    void theTypesAreTheSameAsBefore(final String rest) {
        String type = "de.paladinsinn.torg." + rest;

        assertThat(CloudEventTypeRegistry.TYPE.matcher(type).matches()).isEqualTo(PREVIOUS.matcher(type).matches());
    }

    @Test
    void aVeryLongTypeIsCheckedWithoutADeepStack() {
        String type = "de.paladinsinn.torg.sample.thing" + ".a".repeat(100_000);

        assertThat(CloudEventTypeRegistry.TYPE.matcher(type + ".v1").matches()).isTrue();
        assertThat(CloudEventTypeRegistry.TYPE.matcher(type).matches()).isFalse();
    }

    @Test
    void mapsClassesAndTypesBothWays() {
        CloudEventTypeRegistry registry = new CloudEventTypeRegistry(
                List.of(SampleCreatedV1.class, SampleCreatedV2.class, OtherUpdatedV1.class));

        assertThat(registry.byType("de.paladinsinn.torg.sample.thing.created.v2"))
                .hasValue(new EventTypeDescriptor(SampleCreatedV2.class,
                        "de.paladinsinn.torg.sample.thing.created.v2", "sample.thing.created"));
        assertThat(registry.byClass(SampleCreatedV1.class)).get()
                .extracting(EventTypeDescriptor::routingKey).isEqualTo("sample.thing.created");
        assertThat(registry.byType("de.paladinsinn.torg.sample.thing.created.v3")).isEmpty();
        assertThat(registry.byClass(String.class)).isEmpty();
        assertThat(registry.all()).extracting(EventTypeDescriptor::javaType)
                .containsExactly(SampleCreatedV1.class, SampleCreatedV2.class, OtherUpdatedV1.class);
    }

    @Test
    void acceptsTheSameClassTwice() {
        CloudEventTypeRegistry registry = new CloudEventTypeRegistry(List.of(SampleCreatedV1.class,
                SampleCreatedV1.class));

        assertThat(registry.all()).hasSize(1);
    }

    @Test
    void rejectsAClassWithoutAnnotation() {
        assertThatThrownBy(() -> new CloudEventTypeRegistry(List.of(String.class)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("java.lang.String");
    }

    @Test
    void rejectsATypeOutsideOfTheNamingRule() {
        assertThatThrownBy(() -> new CloudEventTypeRegistry(List.of(BadType.class)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("com.example.created");
    }

    @Test
    void rejectsATypeWithoutVersion() {
        assertThatThrownBy(() -> new CloudEventTypeRegistry(List.of(NoVersion.class)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("v<N>");
    }

    @Test
    void rejectsAnInvalidRoutingKey() {
        assertThatThrownBy(() -> new CloudEventTypeRegistry(List.of(BadRoutingKey.class)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("sample.*");
    }

    @Test
    void rejectsTwoClassesWithTheSameType() {
        assertThatThrownBy(() -> new CloudEventTypeRegistry(List.of(SampleCreatedV1.class, Duplicate.class)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(SampleCreatedV1.class.getName())
                .hasMessageContaining(Duplicate.class.getName());
    }

    @Test
    void rejectsNull() {
        assertThatThrownBy(() -> new CloudEventTypeRegistry(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void descriptorRejectsNull() {
        assertThatThrownBy(() -> new EventTypeDescriptor(null, "t", "r")).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new EventTypeDescriptor(String.class, null, "r"))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new EventTypeDescriptor(String.class, "t", null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void scannerFindsTheConcreteIndependentClassesOfThePackages() {
        List<Class<?>> classes = CloudEventTypeScanner.scan(
                List.of("de.paladinsinn.torg.core.events.fixtures", "de.paladinsinn.torg.core.events.fixtures"),
                getClass().getClassLoader());

        assertThat(classes).containsExactly(OtherUpdatedV1.class, SampleCreatedV1.class, SampleCreatedV2.class,
                        SamplePingV1.class)
                .doesNotContain(AbstractSampleEvent.class, AbstractSampleEvent.Inner.class);
    }

    @Test
    void scannerFindsNothingWithoutPackages() {
        assertThat(CloudEventTypeScanner.scan(List.of(), getClass().getClassLoader())).isEmpty();
    }

    @CloudEventType(value = "com.example.created", routingKey = "sample.thing.created")
    record BadType() {
    }

    @CloudEventType(value = "de.paladinsinn.torg.sample.thing.created", routingKey = "sample.thing.created")
    record NoVersion() {
    }

    @CloudEventType(value = "de.paladinsinn.torg.sample.thing.bad.v1", routingKey = "sample.*")
    record BadRoutingKey() {
    }

    @CloudEventType(value = "de.paladinsinn.torg.sample.thing.created.v1", routingKey = "sample.thing.created")
    record Duplicate() {
    }
}
