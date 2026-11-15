/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.drmfixtures.violating;

import de.paladinsinn.torg.codex.data.repository.SpellRepository;
import lombok.RequiredArgsConstructor;

/** A helper that hides a direct repository read behind an innocent-looking API. */
@RequiredArgsConstructor
public class IndirectSpellLookupHelper {

    private final SpellRepository repository;

    public long count() {
        return repository.count();
    }
}
