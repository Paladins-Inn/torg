/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.event;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the constructors of {@link DomainEvent}.
 */
class DomainEventTest {

    @Test
    void shortConstructorUsesEmptyMetadata() {
        DomainEvent<String> event = new DomainEvent<>("library.synced", "payload");

        assertThat(event.type()).isEqualTo("library.synced");
        assertThat(event.payload()).isEqualTo("payload");
        assertThat(event.metadata()).isEmpty();
    }

    @Test
    void canonicalConstructorKeepsMetadata() {
        DomainEvent<Integer> event = new DomainEvent<>("count", 1, Map.of("tenant", "t1"));

        assertThat(event.metadata()).containsExactly(Map.entry("tenant", "t1"));
        assertThat(event).isEqualTo(new DomainEvent<>("count", 1, Map.of("tenant", "t1")));
    }
}
