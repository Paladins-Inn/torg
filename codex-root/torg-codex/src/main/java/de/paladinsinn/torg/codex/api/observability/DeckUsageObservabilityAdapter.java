/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.observability;

import de.paladinsinn.torg.codex.application.port.in.DeckArchiveFormat;
import de.paladinsinn.torg.codex.application.port.out.DeckUsageObserver;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

/**
 * Driven Micrometer adapter recording authorized deck archive downloads (ADR-032). Bounded
 * cardinality: at most 21 decks x 3 formats = 63 series. Never records caller identity.
 */
@Component
public class DeckUsageObservabilityAdapter implements DeckUsageObserver {

    public static final String DOWNLOAD_COUNTER = "torg.codex.deck.download";

    private final MeterRegistry registry;

    public DeckUsageObservabilityAdapter(final MeterRegistry registry) {
        this.registry = registry;
    }

    @Override
    public void downloadServed(final String deckSlug, final DeckArchiveFormat format) {
        Counter.builder(DOWNLOAD_COUNTER)
                .description("Authorized deck archive downloads")
                .tag("deck", deckSlug)
                .tag("format", format.name())
                .register(registry)
                .increment();
    }
}
