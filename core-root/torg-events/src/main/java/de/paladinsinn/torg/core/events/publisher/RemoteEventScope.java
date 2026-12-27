/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.publisher;

/**
 * Marks the thread while the consumer publishes a received event as a local Spring event (ADR-003). The
 * {@link SpringEventForwarder} skips events published inside the scope, so a received event never goes back to the
 * broker and never loops between replicas.
 *
 * <p>The scope relies on the synchronous delivery of Spring events. An application that delivers all Spring events
 * asynchronously (a custom {@code ApplicationEventMulticaster} with an executor) loses the mark.</p>
 */
public final class RemoteEventScope {
    private static final ThreadLocal<Boolean> ACTIVE = new ThreadLocal<>();

    private RemoteEventScope() {
    }

    /**
     * Runs the action inside the scope and ends the scope afterwards, also on an exception.
     *
     * @param action the action, usually the publication of a received event
     */
    public static void run(final Runnable action) {
        Boolean outer = ACTIVE.get();
        ACTIVE.set(Boolean.TRUE);
        try {
            action.run();
        } finally {
            if (outer == null) {
                ACTIVE.remove();
            }
        }
    }

    /**
     * Tells whether the current thread publishes a received event.
     *
     * @return {@code true} inside {@link #run(Runnable)}
     */
    public static boolean isActive() {
        return ACTIVE.get() != null;
    }
}
