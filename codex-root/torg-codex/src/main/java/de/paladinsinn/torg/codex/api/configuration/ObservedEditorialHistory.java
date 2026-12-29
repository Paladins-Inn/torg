/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.configuration;

import de.paladinsinn.torg.codex.application.port.in.EditorialHistoryQuery;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;

import java.util.UUID;

/**
 * Records the result of every read of the change log like the other editorial operations ({@link ObservedEditorialCatalog}):
 * without identities, values, credentials, or subject identifiers.
 */
@RequiredArgsConstructor
class ObservedEditorialHistory implements EditorialHistoryQuery {
    private final EditorialHistoryQuery history;
    private final MeterRegistry meters;

    @Override
    public Revisions revisions(String area, UUID id, int page, int size) {
        return ObservedEditorialCatalog.observe(meters, "history", area, () -> history.revisions(area, id, page, size));
    }

    @Override
    public Changes changes(String area, UUID id, long revision) {
        return ObservedEditorialCatalog.observe(meters, "changes", area, () -> history.changes(area, id, revision));
    }
}
