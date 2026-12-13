/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.drmfixtures.violating;

import de.paladinsinn.torg.codex.application.port.in.CatalogQuery;
import lombok.RequiredArgsConstructor;

/** Violates A2: a raw catalog query whose entry type cannot be verified. */
@RequiredArgsConstructor
@SuppressWarnings("rawtypes")
public class RawCatalogQueryAdapter {

    private final CatalogQuery query;

    public int size() {
        return query.findAll().size();
    }
}
