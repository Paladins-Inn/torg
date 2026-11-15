/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.drmfixtures.violating;

import de.paladinsinn.torg.codex.application.port.in.CatalogQuery;
import de.paladinsinn.torg.codex.application.port.out.CatalogPersistencePort;
import de.paladinsinn.torg.codex.application.service.CatalogQueryService;
import de.paladinsinn.torg.codex.domain.model.Article;
import de.paladinsinn.torg.codex.domain.model.Spell;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Violates A2/A6: unrestricted product-bound query beans, exposed and disguised. */
@TestConfiguration(proxyBeanMethods = false)
public class UnrestrictedSpellQueryConfiguration {

    @Bean
    CatalogQuery<Spell> unrestrictedSpells() {
        return new CatalogQueryService<>(new InMemorySpellPersistence());
    }

    @Bean
    @SuppressWarnings({"rawtypes", "unchecked"})
    CatalogQuery<Article> disguisedSpells() {
        return (CatalogQuery) new CatalogQueryService<>(new InMemorySpellPersistence());
    }

    /** An in-memory spell persistence port. */
    public static final class InMemorySpellPersistence implements CatalogPersistencePort<Spell> {

        @Override
        public List<Spell> findAll() {
            return List.of();
        }

        @Override
        public Optional<Spell> findById(UUID id) {
            return Optional.empty();
        }

        @Override
        public List<Spell> findByCosm(String cosm) {
            return List.of();
        }
    }
}
