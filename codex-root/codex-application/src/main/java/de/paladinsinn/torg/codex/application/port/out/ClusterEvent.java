/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.out;

/**
 * Marker of events every replica of the application must see (ADR-003, ADR-023, amendments 2026-12-15).
 *
 * <p>Cluster events are published through {@link ClusterEventPort}. Implementations are plain, immutable values
 * (records) without credentials or session ids, because they may travel over the message broker.</p>
 */
public interface ClusterEvent {
}
