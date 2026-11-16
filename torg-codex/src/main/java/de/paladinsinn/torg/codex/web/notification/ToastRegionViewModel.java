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
 */
public record ToastRegionViewModel(
        List<ToastViewModel> initialToasts,
        String streamEndpoint,
        String ackEndpoint) {

    public ToastRegionViewModel {
        initialToasts = initialToasts == null ? List.of() : List.copyOf(initialToasts);
    }

    public static ToastRegionViewModel empty() {
        return new ToastRegionViewModel(List.of(), null, null);
    }
}
