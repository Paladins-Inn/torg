/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.events.codex;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import de.paladinsinn.torg.core.events.api.CloudEventType;

/**
 * The received event {@code torg-codex.cosm.deleted} (ADR-003, event catalogue): a cosm of the Torg Codex was deleted.
 *
 * @param data the public state of the cosm.
 */
@CloudEventType(value = "de.paladinsinn.torg.codex.cosm.deleted.v1", routingKey = "torg-codex.cosm.deleted")
public record CosmDeletedV1(@JsonUnwrapped CosmData data) implements CodexCosmEvent {
    @Override
    public boolean deleted() {
        return true;
    }
}
