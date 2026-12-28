/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.message;

import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The toast about the result of an action (ADR-024): the listeners of the domain events, named {@code *ToastListener},
 * use it, and nobody else. They run in the transaction of the action, so a failure stays here and never rolls the
 * action back.
 */
public final class ActionToasts {
    // The module has no logging library; the applications route the Java platform logging to theirs.
    private static final System.Logger LOG = System.getLogger(ActionToasts.class.getName());

    private ActionToasts() {
    }

    /**
     * @param publisher the publisher of the local events of the application.
     * @param code      maps the domain event to the fixed code; empty for an event without a toast.
     */
    public static void publish(final Consumer<? super UserToastRequested> publisher,
                               final Supplier<Optional<String>> code) {
        try {
            code.get().map(found -> UserToastRequested.of(UserToastRequested.Severity.SUCCESS, found))
                    .ifPresent(publisher);
        } catch (RuntimeException failure) {
            LOG.log(System.Logger.Level.WARNING, "No toast for the result of an action. reason={0}", failure);
        }
    }
}
