/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.events.codex;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import de.paladinsinn.torg.core.events.api.CloudEventType;

/**
 * The received event {@code torg-codex.faction.deleted} (ADR-003, event catalogue): a faction of the Torg Codex was deleted.
 *
 * @param data the public state of the faction.
 */
@CloudEventType(value = "de.paladinsinn.torg.codex.faction.deleted.v1", routingKey = "torg-codex.faction.deleted")
public record FactionDeletedV1(@JsonUnwrapped FactionData data) implements CodexFactionEvent {
    @Override
    public boolean deleted() {
        return true;
    }
}
