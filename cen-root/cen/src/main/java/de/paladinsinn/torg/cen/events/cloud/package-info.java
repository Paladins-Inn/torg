/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

/**
 * The published events of Core Earth News (ADR-003, ADR-065, event catalogue): one class with {@code @CloudEventType}
 * per routing key {@code cen.article.<event>}, their data, and the adapter of the ports {@code ArticleEventPort} and
 * {@code ArticleDeletionEventPort}. The adapter sends the events to the exchange {@code cen.events} through
 * {@code EventSender} after the commit. The type registry finds the classes below {@code torg.events.packages}.
 */
package de.paladinsinn.torg.cen.events.cloud;
