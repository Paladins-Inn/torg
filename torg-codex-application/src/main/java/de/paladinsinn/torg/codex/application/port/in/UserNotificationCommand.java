/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import java.util.List;

/**
 * Driving port for queuing domain-agnostic user notifications into a single session channel or
 * broadcasting to all currently authenticated user sessions (ADR-024).
 */
public interface UserNotificationCommand {

    UserNotification notifySession(
            String channelId,
            NotificationSeverity severity,
            String title,
            String message,
            NotificationAction action);

    List<UserNotification> notifyAllAuthenticated(
            NotificationSeverity severity,
            String title,
            String message,
            NotificationAction action);

    default List<UserNotification> dispatch(
            final NotificationTarget target,
            final NotificationSeverity severity,
            final String title,
            final String message,
            final NotificationAction action) {
        if (target == null) {
            throw new IllegalArgumentException("target must not be null.");
        }
        return switch (target) {
            case NotificationTarget.SessionChannel session ->
                    List.of(notifySession(session.channelId(), severity, title, message, action));
            case NotificationTarget.AllAuthenticatedUsers ignored ->
                    notifyAllAuthenticated(severity, title, message, action);
        };
    }

    default UserNotification notifyInfo(final String channelId, final String title, final String message) {
        return notifySession(channelId, NotificationSeverity.INFO, title, message, null);
    }

    default UserNotification notifyInfo(
            final String channelId,
            final String title,
            final String message,
            final NotificationAction action) {
        return notifySession(channelId, NotificationSeverity.INFO, title, message, action);
    }

    default UserNotification notifySuccess(final String channelId, final String title, final String message) {
        return notifySession(channelId, NotificationSeverity.SUCCESS, title, message, null);
    }

    default UserNotification notifySuccess(
            final String channelId,
            final String title,
            final String message,
            final NotificationAction action) {
        return notifySession(channelId, NotificationSeverity.SUCCESS, title, message, action);
    }

    default UserNotification notifyWarning(final String channelId, final String title, final String message) {
        return notifySession(channelId, NotificationSeverity.WARNING, title, message, null);
    }

    default UserNotification notifyWarning(
            final String channelId,
            final String title,
            final String message,
            final NotificationAction action) {
        return notifySession(channelId, NotificationSeverity.WARNING, title, message, action);
    }

    default UserNotification notifyError(final String channelId, final String title, final String message) {
        return notifySession(channelId, NotificationSeverity.ERROR, title, message, null);
    }

    default UserNotification notifyError(
            final String channelId,
            final String title,
            final String message,
            final NotificationAction action) {
        return notifySession(channelId, NotificationSeverity.ERROR, title, message, action);
    }
}
