/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.autoconfigure;

import org.springframework.boot.diagnostics.AbstractFailureAnalyzer;
import org.springframework.boot.diagnostics.FailureAnalysis;

/**
 * Explains a {@link MailSenderMissingException}: Spring Boot logs the analysis at level ERROR when the start fails.
 * The class is registered in {@code META-INF/spring.factories} (ADR-055).
 */
class MailSenderMissingFailureAnalyzer extends AbstractFailureAnalyzer<MailSenderMissingException> {
    @Override
    protected FailureAnalysis analyze(Throwable rootFailure, MailSenderMissingException cause) {
        return new FailureAnalysis("The email channel of the notifications is enabled "
                + "(torg.notifications.mail.enabled=true), but the property spring.mail.host is not set, so Spring Boot "
                + "creates no JavaMailSender.",
                "Set spring.mail.host (and, if needed, spring.mail.port, spring.mail.username, and "
                        + "spring.mail.password), or set torg.notifications.mail.enabled=false.",
                cause);
    }
}
