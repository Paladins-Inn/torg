/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.api;

import java.util.Objects;

/**
 * One rendered body of a notification.
 *
 * @param type    the type of the body
 * @param content the content, ready to send
 */
public record RenderedBody(BodyType type, String content) {
    public RenderedBody {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(content, "content");
    }
}
