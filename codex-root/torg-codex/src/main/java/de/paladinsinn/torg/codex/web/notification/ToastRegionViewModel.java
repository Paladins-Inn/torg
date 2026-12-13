/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import java.util.List;

/**
 * View model configuring the server-rendered toast container and optional SSE stream subscription
 * on reader and administrative layouts (ADR-024).
 *
 * @param initialToasts  pending session toasts plus any request-scoped error toasts
 * @param streamEndpoint SSE stream URL when a session channel exists, or {@code null}
 * @param ackEndpoint    CSRF-protected acknowledgment URL when a session channel exists, or {@code null}
 * @param syncIndicator  reader sidebar library sync indicator ({@link SyncIndicator#NONE} on admin pages)
 */
public record ToastRegionViewModel(
        List<ToastViewModel> initialToasts,
        String streamEndpoint,
        String ackEndpoint,
        SyncIndicator syncIndicator) {

    /**
     * Normalizes the toast list to an immutable copy and a missing indicator to {@link SyncIndicator#NONE}.
     *
     * @param initialToasts  pending session toasts plus any request-scoped error toasts
     * @param streamEndpoint SSE stream URL, or {@code null}
     * @param ackEndpoint    acknowledgment URL, or {@code null}
     * @param syncIndicator  library sync indicator, or {@code null}
     */
    public ToastRegionViewModel {
        initialToasts = initialToasts == null ? List.of() : List.copyOf(initialToasts);
        syncIndicator = syncIndicator == null ? SyncIndicator.NONE : syncIndicator;
    }

    /**
     * Region without a library sync indicator.
     *
     * @param initialToasts  pending session toasts plus any request-scoped error toasts
     * @param streamEndpoint SSE stream URL, or {@code null}
     * @param ackEndpoint    acknowledgment URL, or {@code null}
     */
    public ToastRegionViewModel(
            final List<ToastViewModel> initialToasts,
            final String streamEndpoint,
            final String ackEndpoint) {
        this(initialToasts, streamEndpoint, ackEndpoint, SyncIndicator.NONE);
    }

    public static ToastRegionViewModel empty() {
        return new ToastRegionViewModel(List.of(), null, null);
    }
}
