/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.fixtures;

import de.paladinsinn.torg.core.events.api.CloudEventType;

/** An annotated abstract class, which the scanner skips. */
@CloudEventType(value = "de.paladinsinn.torg.sample.thing.abstract.v1", routingKey = "sample.thing.abstract")
public abstract class AbstractSampleEvent {

    /** An annotated inner class, which the scanner skips because it is not independent. */
    @CloudEventType(value = "de.paladinsinn.torg.sample.thing.inner.v1", routingKey = "sample.thing.inner")
    public class Inner {
    }
}
