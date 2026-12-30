/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.adapter.out.persistence;

import de.paladinsinn.torg.codex.data.mapper.MiracleListEntityMapper;
import de.paladinsinn.torg.codex.data.model.MiracleList;
import de.paladinsinn.torg.codex.data.repository.MiracleListRepository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Outbound persistence adapter exposing {@link MiracleList} domain models backed by the
 * {@code MiracleList} JPA entity via {@link MiracleListEntityMapper}.
 */
@Transactional(readOnly = true)
public class JpaMiracleListPersistenceAdapter
        extends AbstractJpaCatalogPersistenceAdapter<MiracleList, de.paladinsinn.torg.codex.domain.model.MiracleList> {

    public JpaMiracleListPersistenceAdapter(final MiracleListRepository repository, final MiracleListEntityMapper mapper) {
        super(repository, entity -> mapper.toDomain(entity), repository::findByCosm);
    }
}
