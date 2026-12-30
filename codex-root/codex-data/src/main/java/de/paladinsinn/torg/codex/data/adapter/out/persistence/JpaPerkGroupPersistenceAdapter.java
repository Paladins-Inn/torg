/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.adapter.out.persistence;

import de.paladinsinn.torg.codex.data.mapper.PerkGroupEntityMapper;
import de.paladinsinn.torg.codex.data.model.PerkGroup;
import de.paladinsinn.torg.codex.data.repository.PerkGroupRepository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Outbound persistence adapter exposing {@link PerkGroup} domain models backed by the
 * {@code PerkGroup} JPA entity via {@link PerkGroupEntityMapper}.
 */
@Transactional(readOnly = true)
public class JpaPerkGroupPersistenceAdapter
        extends AbstractJpaCatalogPersistenceAdapter<PerkGroup, de.paladinsinn.torg.codex.domain.model.PerkGroup> {

    public JpaPerkGroupPersistenceAdapter(final PerkGroupRepository repository, final PerkGroupEntityMapper mapper) {
        super(repository, entity -> mapper.toDomain(entity), cosm -> {
            throw new UnsupportedOperationException("PerkGroups cannot be filtered by cosm.");
        });
    }
}
