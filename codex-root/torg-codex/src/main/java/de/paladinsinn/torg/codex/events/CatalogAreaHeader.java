/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.events;

import de.paladinsinn.torg.core.events.api.CloudEventMessageHeaders;
import de.paladinsinn.torg.core.events.api.CloudEventType;

import java.util.Map;

/**
 * The extension attribute {@value #HEADER} of the published events of the catalog (ADR-003, event catalogue): the name of
 * the catalog area, so a consumer or a filter selects the events of an area without reading the data. By default it is
 * the second word of the routing key, for example {@code spell-list} in {@code torg-codex.spell-list.updated}.
 */
public interface CatalogAreaHeader extends CloudEventMessageHeaders {
    /** The name of the header. */
    String HEADER = "ce-catalogarea";

    @Override
    default Map<String, String> messageHeaders() {
        String routingKey = getClass().getAnnotation(CloudEventType.class).routingKey();
        return Map.of(HEADER, routingKey.split("\\.")[1]);
    }
}
