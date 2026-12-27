/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

/**
 * The published events of the DCIS (ADR-003, event catalogue): one class with {@code @CloudEventType} per routing key
 * of the catalogue, and the data of each area. The domain events stay free of frameworks in {@code dcis-domain}; this
 * adapter maps them to these classes, and {@code torg-events} sends them to the exchange {@code dcis.events} after the
 * commit ({@code torg.events.packages}).
 */
package de.paladinsinn.torg.dcis.api.events.cloud;
