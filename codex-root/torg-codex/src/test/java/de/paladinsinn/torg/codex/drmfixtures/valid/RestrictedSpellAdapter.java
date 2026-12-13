/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.drmfixtures.valid;

import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery;
import de.paladinsinn.torg.codex.domain.model.Spell;
import lombok.RequiredArgsConstructor;

/** Valid: a new inbound adapter reading product-bound entries through the restricted port. */
@RequiredArgsConstructor
public class RestrictedSpellAdapter {

    private final RestrictedCatalogQuery<Spell> spells;

    public int visible() {
        return spells.findAll().size();
    }
}
