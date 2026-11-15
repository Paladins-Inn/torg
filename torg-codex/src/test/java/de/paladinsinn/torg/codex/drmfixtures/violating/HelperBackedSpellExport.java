/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.drmfixtures.violating;

import lombok.RequiredArgsConstructor;

/** Violates A1 indirectly: an export depending only on a helper that reads persistence. */
@RequiredArgsConstructor
public class HelperBackedSpellExport {

    private final IndirectSpellLookupHelper helper;

    public String export() {
        return "spells=" + helper.count();
    }
}
