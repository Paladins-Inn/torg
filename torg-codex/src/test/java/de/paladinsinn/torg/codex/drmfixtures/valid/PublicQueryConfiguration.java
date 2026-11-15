/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.drmfixtures.valid;

import de.paladinsinn.torg.codex.application.port.in.CatalogQuery;
import de.paladinsinn.torg.codex.domain.model.Article;
import de.paladinsinn.torg.codex.domain.model.Publication;
import de.paladinsinn.torg.codex.domain.model.Tag;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Valid: the three public reference-data areas bound to unrestricted queries. */
@TestConfiguration(proxyBeanMethods = false)
public class PublicQueryConfiguration {

    @Bean
    CatalogQuery<Article> articles() {
        return new EmptyQuery<>();
    }

    @Bean
    CatalogQuery<Publication> publications() {
        return new EmptyQuery<>();
    }

    @Bean
    CatalogQuery<Tag> tags() {
        return new EmptyQuery<>();
    }

    /**
     * An empty query.
     *
     * @param <T> the entry type
     */
    public static final class EmptyQuery<T> implements CatalogQuery<T> {

        @Override
        public List<T> findAll() {
            return List.of();
        }

        @Override
        public Optional<T> findById(UUID id) {
            return Optional.empty();
        }

        @Override
        public List<T> findByCosm(String cosm) {
            return List.of();
        }
    }
}
