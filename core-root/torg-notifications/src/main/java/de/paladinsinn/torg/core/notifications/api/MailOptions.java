/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.api;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Email features of a notification.
 *
 * @param replyTo     a reply address that replaces the one of the sender profile
 * @param attachments files attached to the email
 */
public record MailOptions(Optional<EmailDestination> replyTo, List<Attachment> attachments) implements ChannelOptions {
    public MailOptions {
        replyTo = Objects.requireNonNullElse(replyTo, Optional.empty());
        attachments = attachments == null ? List.of() : List.copyOf(attachments);
    }
}
