/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.service;

import io.micrometer.context.ContextRegistry;
import io.micrometer.context.ContextSnapshotFactory;
import io.micrometer.context.ThreadLocalAccessor;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.core.task.TaskDecorator;

import java.util.Locale;

/**
 * Runs every delivery task with an empty security context and clears it afterwards (constitution II, ADR-055).
 * Only the observability context, such as {@code sessionId} and {@code traceId}, is handed over (ADR-022). The tenant
 * and the locale travel in the request, not in a thread-local context.
 * <p>
 * The decorator works on the thread-local accessors of the context-propagation registry. It needs no Spring Security
 * on the class path: every accessor whose key names a security context is reset before and after the task and is
 * never captured.
 */
public class NotificationTaskDecorator implements TaskDecorator {
    private final ContextRegistry registry;
    private final ContextSnapshotFactory snapshots;

    // Explicit constructor: the snapshot factory is built from the registry, and one overload uses the default registry.
    public NotificationTaskDecorator() {
        this(ContextRegistry.getInstance());
    }

    // Explicit constructor: the snapshot factory is built from the registry, and one overload uses the default registry.
    public NotificationTaskDecorator(ContextRegistry registry) {
        this.registry = registry;
        this.snapshots = ContextSnapshotFactory.builder()
                .contextRegistry(registry)
                .captureKeyPredicate(key -> !isSecurityContext(key))
                .clearMissing(true)
                .build();
    }

    @Override
    public Runnable decorate(Runnable runnable) {
        var snapshot = snapshots.captureAll();
        return () -> {
            clearSecurityContexts();
            try (var ignored = snapshot.setThreadLocals()) {
                runnable.run();
            } finally {
                clearSecurityContexts();
                LocaleContextHolder.resetLocaleContext();
            }
        };
    }

    private void clearSecurityContexts() {
        for (ThreadLocalAccessor<?> accessor : registry.getThreadLocalAccessors()) {
            if (isSecurityContext(accessor.key())) {
                accessor.setValue();
            }
        }
    }

    /** @return whether the key of a thread-local accessor names a security context */
    static boolean isSecurityContext(Object key) {
        return String.valueOf(key).toLowerCase(Locale.ROOT).contains("security");
    }
}
