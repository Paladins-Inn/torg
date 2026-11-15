/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.drmfixtures.violating.page;

import de.paladinsinn.torg.codex.data.adapter.out.persistence.JpaSpellPersistenceAdapter;
import lombok.RequiredArgsConstructor;

/** Violates A1: a server-rendered page/export outside {@code api..} using a concrete persistence adapter. */
@RequiredArgsConstructor
public class SpellCatalogPage {

    private final JpaSpellPersistenceAdapter adapter;

    public String render() {
        return adapter.findAll().toString();
    }
}
