/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.out;

import java.io.Serial;
import java.util.Objects;

/**
 * The AI service gave no usable answer (ADR-071). The message holds no content of the request or the answer.
 */
public class ArticleWriterException extends RuntimeException {
    @Serial
    private static final long serialVersionUID = 1L;

    private final String reason;

    /**
     * @param reason the reason in lower case with hyphens, for example {@code rate-limited}.
     * @param cause  the error of the service, or {@code null}.
     */
    public ArticleWriterException(final String reason, final Throwable cause) {
        super("AI writer failed: " + reason, cause);
        this.reason = Objects.requireNonNull(reason, "reason");
    }

    /**
     * @return the reason, for example {@code rate-limited}.
     */
    public String getReason() {
        return reason;
    }
}
