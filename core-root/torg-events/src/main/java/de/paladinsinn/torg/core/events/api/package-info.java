/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

/**
 * The framework-free contract of {@code torg-events} (ADR-003): the annotation {@link
 * de.paladinsinn.torg.core.events.api.CloudEventType}, the optional {@link
 * de.paladinsinn.torg.core.events.api.CloudEventSubject}, {@link
 * de.paladinsinn.torg.core.events.api.CloudEventTimeToLive}, and {@link
 * de.paladinsinn.torg.core.events.api.CloudEventMessageHeaders}, the filter SPI {@link
 * de.paladinsinn.torg.core.events.api.EventFilter}, and the port {@link
 * de.paladinsinn.torg.core.events.api.EventSender}. The package depends only on Java SE, so event classes in a domain
 * module can use it without Spring.
 */
package de.paladinsinn.torg.core.events.api;
