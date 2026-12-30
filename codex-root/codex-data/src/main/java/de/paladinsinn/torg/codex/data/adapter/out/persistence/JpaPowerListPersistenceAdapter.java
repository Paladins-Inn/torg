/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.adapter.out.persistence;

import de.paladinsinn.torg.codex.data.mapper.PowerListEntityMapper;
import de.paladinsinn.torg.codex.data.model.PowerList;
import de.paladinsinn.torg.codex.data.repository.PowerListRepository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Outbound persistence adapter exposing {@link PowerList} domain models backed by the
 * {@code PowerList} JPA entity via {@link PowerListEntityMapper}.
 */
@Transactional(readOnly = true)
public class JpaPowerListPersistenceAdapter
        extends AbstractJpaCatalogPersistenceAdapter<PowerList, de.paladinsinn.torg.codex.domain.model.PowerList> {

    public JpaPowerListPersistenceAdapter(final PowerListRepository repository, final PowerListEntityMapper mapper) {
        super(repository, entity -> mapper.toDomain(entity), repository::findByCosm);
    }
}
