/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

/**
 * The dead letter handling of the {@code group} subscriptions with {@code retry.enabled} (ADR-003): the consumer of
 * the dead letter queue that retries a message with growing delays and finally parks it, and the publisher with
 * publisher confirms that it uses.
 */
package de.paladinsinn.torg.core.events.deadletter;
