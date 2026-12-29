/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.events.codex;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import de.paladinsinn.torg.core.events.api.CloudEventType;

/**
 * The received event {@code torg-codex.faction.updated} (ADR-003, event catalogue): a faction of the Torg Codex changed, or was sent again.
 *
 * @param data the public state of the faction.
 */
@CloudEventType(value = "de.paladinsinn.torg.codex.faction.updated.v1", routingKey = "torg-codex.faction.updated")
public record FactionUpdatedV1(@JsonUnwrapped FactionData data) implements CodexFactionEvent {
}
