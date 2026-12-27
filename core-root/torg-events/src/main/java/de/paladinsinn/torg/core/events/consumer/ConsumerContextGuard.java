/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.consumer;

/**
 * Clears a thread-bound context before and after the consumer delivers a received event (ADR-003, constitution II).
 * The consumer threads of the broker are shared; a guard makes sure that no listener runs with a context that an
 * earlier listener left behind, and that no context outlives the delivery. The module registers a guard for the Spring
 * Security {@code SecurityContext} when Spring Security is present; an application MAY add guards for its own
 * contexts, for example a tenant.
 */
@FunctionalInterface
public interface ConsumerContextGuard {

    /** Clears the context of the current thread. */
    void clear();
}
