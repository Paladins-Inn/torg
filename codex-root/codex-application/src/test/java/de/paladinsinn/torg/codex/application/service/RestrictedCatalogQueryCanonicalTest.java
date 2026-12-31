/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery;
import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery.Canonical;
import de.paladinsinn.torg.codex.application.port.out.CatalogPersistencePort;
import de.paladinsinn.torg.codex.domain.access.CatalogAccessPolicy;
import de.paladinsinn.torg.codex.domain.access.EntryAccess;
import de.paladinsinn.torg.codex.domain.access.OwnedProducts;
import de.paladinsinn.torg.codex.domain.markup.EntityType;
import de.paladinsinn.torg.codex.domain.model.Spell;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * G7 of {@link RestrictedCatalogQuery}: the readable entries with the canonical slugs of their detail pages (ADR-069).
 * The service computes the slugs over every entry of the area, like {@code findByIdentifier}; the default of the port
 * over the readable entries.
 */
class RestrictedCatalogQueryCanonicalTest {
    private final Spell orphan = spell("00000000-0000-4000-8000-000000000001", Set.of());
    private final Spell free = spell("10000000-0000-4000-8000-000000000002", Set.of("core-rulebook"));
    private final Spell gated = spell("20000000-0000-4000-8000-000000000003", Set.of("sourcebook-aysle"));

    private static Spell spell(final String id, final Set<String> products) {
        return new Spell(UUID.fromString(id), "Fireball", null, products, null, null, null, null, null, null, "text",
                null);
    }

    @Test
    void theServiceComputesTheSlugsOverEveryEntryAndReportsTheUnassignedOne() {
        List<UUID> reported = new ArrayList<>();
        var service = new RestrictedCatalogQueryService<>(EntityType.SPELL,
                new Persistence(List.of(orphan, free, gated)), OwnedProducts::anonymous, (area, id, name) -> reported.add(id), new CatalogAccessPolicy());

        assertThat(service.peekAllCanonical()).containsExactly(new Canonical<>(free, "fireball-10000000"));
        assertThat(service.findByIdentifier("fireball-10000000")).isEqualTo(EntryAccess.granted(free));
        assertThat(reported).containsExactly(orphan.id());
    }

    @Test
    void theDefaultComputesTheSlugsOverTheReadableEntries() {
        RestrictedCatalogQuery<Spell> readable = new RestrictedCatalogQuery<>() {
            @Override
            public EditorialPage editorialSearch(final String search, final int offset, final int limit) {
                return new EditorialPage(List.of(), null);
            }

            @Override
            public Optional<EditorialDetail<Spell>> editorialDetail(final UUID id) {
                return Optional.empty();
            }

            @Override
            public List<Spell> findAll() {
                return List.of(free);
            }

            @Override
            public List<Spell> findByCosm(final String cosm) {
                return List.of();
            }

            @Override
            public EntryAccess<Spell> findById(final UUID id) {
                return EntryAccess.absent();
            }
        };

        assertThat(readable.peekAllCanonical()).containsExactly(new Canonical<>(free, "fireball"));
    }

    private record Persistence(List<Spell> entries) implements CatalogPersistencePort<Spell> {
        @Override
        public List<Spell> findAll() {
            return entries;
        }

        @Override
        public Optional<Spell> findById(final UUID id) {
            return entries.stream().filter(entry -> entry.id().equals(id)).findFirst();
        }

        @Override
        public List<Spell> findByCosm(final String cosm) {
            return List.of();
        }
    }
}
