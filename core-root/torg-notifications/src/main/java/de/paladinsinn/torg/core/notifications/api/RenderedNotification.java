/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.api;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * A notification rendered for one output format. Delivery channels send only rendered results (ADR-055).
 *
 * @param format  the output format
 * @param locale  the locale of the texts
 * @param subject the subject as plain text without control characters
 * @param bodies  the bodies in their order
 */
public record RenderedNotification(OutputFormat format, Locale locale, String subject, List<RenderedBody> bodies) {
    public RenderedNotification {
        Objects.requireNonNull(format, "format");
        Objects.requireNonNull(locale, "locale");
        Objects.requireNonNull(subject, "subject");
        bodies = List.copyOf(bodies);
    }

    /** @return the first body of the type */
    public Optional<String> body(BodyType type) {
        return bodies(type).stream().findFirst();
    }

    /** @return all bodies of the type in their order */
    public List<String> bodies(BodyType type) {
        return bodies.stream().filter(body -> body.type() == type).map(RenderedBody::content).toList();
    }
}
