/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.api;

import java.util.Map;

/**
 * Optional interface of an event class that adds headers to its messages (ADR-003), for example a CloudEvent extension
 * attribute such as {@code ce-catalogarea}. Consumers and filters can then select events without reading the data.
 *
 * <p>The publisher refuses reserved names: the attributes that it writes itself ({@code ce-specversion},
 * {@code ce-id}, {@code ce-source}, {@code ce-type}, {@code ce-subject}, {@code ce-time}), {@code contentType},
 * {@code id}, {@code timestamp}, and every name with the prefix {@code torg-}, {@code amqp_}, {@code scst_}, or
 * {@code x-}, without regard to case. A header carries no personal data, no credentials, and no contact data.</p>
 *
 * <p>The method name does not follow the bean convention, so Jackson does not write it into the event data.</p>
 */
public interface CloudEventMessageHeaders {

    /**
     * Returns the additional headers of the message.
     *
     * @return the header names and values, or {@code null} or an empty map if there are none
     */
    Map<String, String> messageHeaders();
}
