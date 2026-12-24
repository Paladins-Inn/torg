/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.autoconfigure;

/**
 * Thrown when {@code torg.notifications.mail.enabled=true} but the context has no {@code JavaMailSender}, because
 * {@code spring.mail.host} is not set (ADR-055). {@link MailSenderMissingFailureAnalyzer} describes it at the start.
 */
public class MailSenderMissingException extends IllegalStateException {
    /** The message of the failed start; it names the property that creates the mail sender. */
    static final String MESSAGE = "torg.notifications.mail.enabled is true, but there is no JavaMailSender: "
            + "spring.mail.host is not set";

    /** Creates the exception with the standard message. */
    public MailSenderMissingException() {
        super(MESSAGE);
    }
}
