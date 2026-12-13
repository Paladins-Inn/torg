/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Verifies the default read methods of {@link CatalogQuery}. */
class CatalogQueryTest {

    private final UUID id = UUID.randomUUID();
    private final StubQuery query = new StubQuery(Map.of(id, "entry"));

    @Test
    void peekAllDelegatesToFindAll() {
        assertThat(query.peekAll()).containsExactly("entry");
        assertThat(query.findAllCalls).isEqualTo(1);
    }

    @Test
    void findByIdentifierResolvesUuidStrings() {
        assertThat(query.findByIdentifier(id.toString())).contains("entry");
        assertThat(query.lookups).containsExactly(id);
    }

    @Test
    void findByIdentifierTreatsSlugsAsAbsentWithoutLookup() {
        assertThat(query.findByIdentifier("some-slug")).isEmpty();
        assertThat(query.findByIdentifier(null)).isEmpty();
        assertThat(query.lookups).isEmpty();
    }

    /** Minimal query over a fixed map. */
    private static final class StubQuery implements CatalogQuery<String> {
        private final Map<UUID, String> entries;
        private final List<UUID> lookups = new ArrayList<>();
        private int findAllCalls;

        StubQuery(Map<UUID, String> entries) {
            this.entries = entries;
        }

        @Override
        public List<String> findAll() {
            findAllCalls++;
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
