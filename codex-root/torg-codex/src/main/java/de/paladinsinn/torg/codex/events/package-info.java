/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

/**
 * The events that the Torg Codex sends to other systems (ADR-003, event catalogue): the event classes of the factions
 * and the cosms with their data, and {@link de.paladinsinn.torg.codex.events.CatalogCloudEventPublisher}, which maps the
 * domain events of the editorial catalog to them. The cluster events between the replicas of the Torg Codex live in
 * {@code de.paladinsinn.torg.codex.messaging}.
 */
package de.paladinsinn.torg.codex.events;
