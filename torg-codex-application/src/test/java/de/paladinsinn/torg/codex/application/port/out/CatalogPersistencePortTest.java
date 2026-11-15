/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.out;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class CatalogPersistencePortTest {

    private final UUID first = UUID.randomUUID();
    private final UUID second = UUID.randomUUID();
    private final RecordingPort port = new RecordingPort(Map.of(first, "first", second, "second"));

    @Test
    void defaultBatchReadReturnsOnlyRequestedExistingEntries() {
        assertThat(port.findAllById(List.of(second, UUID.randomUUID(), first))).containsExactly("second", "first");
    }

    @Test
    void defaultBatchReadLooksUpEveryDistinctIdOnce() {
        port.findAllById(List.of(first, first, second));

        assertThat(port.lookups).containsExactly(first, second);
    }

    @Test
    void defaultBatchReadOfNoIdsReadsNothing() {
        assertThat(port.findAllById(List.of())).isEmpty();
        assertThat(port.findAllById(null)).isEmpty();
        assertThat(port.lookups).isEmpty();
    }

    /** A port with entries of a type without id accessor, implementing only the mandatory reads. */
    static final class RecordingPort implements CatalogPersistencePort<String> {
        private final Map<UUID, String> entries;
        final List<UUID> lookups = new ArrayList<>();

        RecordingPort(Map<UUID, String> entries) {
            this.entries = entries;
        }

        @Override
        public List<String> findAll() {
            return List.copyOf(entries.values());
        }

        @Override
        public Optional<String> findById(UUID id) {
            lookups.add(id);
            return Optional.ofNullable(entries.get(id));
        }

        @Override
        public List<String> findByCosm(String cosm) {
            return List.of();
        }
    }
}
