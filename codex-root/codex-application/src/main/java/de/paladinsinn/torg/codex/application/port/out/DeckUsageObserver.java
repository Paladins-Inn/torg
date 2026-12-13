/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.out;

import de.paladinsinn.torg.codex.application.port.in.DeckArchiveFormat;

/**
 * Driven port reporting authorized deck archive downloads (ADR-032). Never invoked for a denied
 * or not-found request -- only once {@code DeckDownloadQuery.prepare} has returned {@code Ready}.
 */
public interface DeckUsageObserver {

    DeckUsageObserver NO_OP = (deckSlug, format) -> {
    };

    void downloadServed(String deckSlug, DeckArchiveFormat format);
}
