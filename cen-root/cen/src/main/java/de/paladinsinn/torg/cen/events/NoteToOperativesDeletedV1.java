/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.events;

import de.paladinsinn.torg.core.events.api.CloudEventType;

/**
 * The DCIS event {@code dcis.note-to-operatives.deleted} (event catalogue, ADR-065).
 */
@CloudEventType(value = "de.paladinsinn.torg.dcis.note-to-operatives.deleted.v1",
        routingKey = "dcis.note-to-operatives.deleted")
public class NoteToOperativesDeletedV1 extends NoteToOperativesEvent {
}
