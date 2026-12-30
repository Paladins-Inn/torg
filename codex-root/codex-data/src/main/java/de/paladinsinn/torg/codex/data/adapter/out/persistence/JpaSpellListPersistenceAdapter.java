/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.adapter.out.persistence;

import de.paladinsinn.torg.codex.data.mapper.SpellListEntityMapper;
import de.paladinsinn.torg.codex.data.model.SpellList;
import de.paladinsinn.torg.codex.data.repository.SpellListRepository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Outbound persistence adapter exposing {@link SpellList} domain models backed by the
 * {@code SpellList} JPA entity via {@link SpellListEntityMapper}.
 */
@Transactional(readOnly = true)
public class JpaSpellListPersistenceAdapter
        extends AbstractJpaCatalogPersistenceAdapter<SpellList, de.paladinsinn.torg.codex.domain.model.SpellList> {

    public JpaSpellListPersistenceAdapter(final SpellListRepository repository, final SpellListEntityMapper mapper) {
        super(repository, entity -> mapper.toDomain(entity), repository::findByCosm);
    }
}
