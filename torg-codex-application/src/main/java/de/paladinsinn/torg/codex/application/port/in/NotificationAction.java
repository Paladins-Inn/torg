/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

/**
 * Optional interactive action offered on a {@link UserNotification} toast.
 *
 * @param label      short user-facing button/link label
 * @param kind       interaction type
 * @param targetPath internal root-relative path for {@link NotificationActionKind#NAVIGATE_URL}, or {@code null}
 */
public record NotificationAction(
        String label,
        NotificationActionKind kind,
        String targetPath) {

    /**
     * Creates a one-click reload action for the currently open page.
     *
     * @param label button label
     * @return reload action
     */
    public static NotificationAction reloadCurrentPage(final String label) {
        return new NotificationAction(label, NotificationActionKind.RELOAD_CURRENT_PAGE, null);
    }

    /**
     * Creates an internal navigation action pointing to an application-local path.
     *
     * @param label      link label
     * @param targetPath internal root-relative path starting with {@code /}
     * @return navigation action
     */
    public static NotificationAction navigateUrl(final String label, final String targetPath) {
        return new NotificationAction(label, NotificationActionKind.NAVIGATE_URL, targetPath);
    }
}
