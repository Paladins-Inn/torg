/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

/**
 * Identifies the isolated UI layout shell consuming toast fragments over SSE (ADR-020, ADR-024).
 */
public enum NotificationSurface {
    CODEX("codex/fragments/toasts.jte"),
    ADMIN("admin/fragments/toasts.jte");

    private final String templateName;

    NotificationSurface(final String templateName) {
        this.templateName = templateName;
    }

    public String templateName() {
        return templateName;
    }
}
