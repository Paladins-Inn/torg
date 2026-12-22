/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.api;

import java.util.Objects;

/**
 * Event that asks for a notification. Publishing it has the same effect as {@link NotificationCommand#send}.
 *
 * @param request the notification to deliver
 */
public record NotificationRequested(NotificationRequest request) {
    public NotificationRequested {
        Objects.requireNonNull(request, "request");
    }
}
