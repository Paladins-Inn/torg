/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.expiring;

import de.paladinsinn.torg.core.events.api.CloudEventMessageHeaders;
import de.paladinsinn.torg.core.events.api.CloudEventSubject;
import de.paladinsinn.torg.core.events.api.CloudEventTimeToLive;
import de.paladinsinn.torg.core.events.api.CloudEventType;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

/**
 * A test event that expires after {@code ttlMillis} and carries the header {@code ce-catalogarea}. It lives in a
 * package of its own, so the scans of the fixture package stay unchanged.
 *
 * @param id        the id of the thing
 * @param name      the name of the thing
 * @param ttlMillis the time to live in milliseconds
 */
@CloudEventType(value = "de.paladinsinn.torg.sample.thing.expiring.v1", routingKey = "sample.thing.expiring")
public record SampleExpiringV1(UUID id, String name, long ttlMillis)
        implements CloudEventSubject, CloudEventTimeToLive, CloudEventMessageHeaders {
    @Override
    public String cloudEventSubject() {
        return id.toString();
    }

    @Override
    public Duration timeToLive() {
        return Duration.ofMillis(ttlMillis);
    }

    @Override
    public Map<String, String> messageHeaders() {
        return Map.of("ce-catalogarea", "sample");
    }
}
