/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.repository;

import de.paladinsinn.torg.codex.data.model.TorgEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.NoRepositoryBean;

import java.util.Optional;
import java.util.UUID;

/**
 * Base of the repositories of the lists and groups.
 *
 * @param <E> the entity type
 */
@NoRepositoryBean
public interface NamedCatalogRepository<E extends TorgEntity> extends JpaRepository<E, UUID> {

    Optional<E> findByNameIgnoreCase(String name);
}
