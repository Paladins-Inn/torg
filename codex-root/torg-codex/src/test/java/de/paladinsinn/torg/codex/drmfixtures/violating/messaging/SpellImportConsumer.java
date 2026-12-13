/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.drmfixtures.violating.messaging;

import de.paladinsinn.torg.codex.application.port.out.CatalogPersistencePort;
import de.paladinsinn.torg.codex.domain.model.Spell;
import lombok.RequiredArgsConstructor;

import java.util.UUID;

/** Violates A1: a message consumer outside {@code api..} reading the catalog persistence port. */
@RequiredArgsConstructor
public class SpellImportConsumer {

    private final CatalogPersistencePort<Spell> spells;

    public boolean onMessage(UUID id) {
        return spells.findById(id).isPresent();
    }
}
