/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.in;

import de.paladinsinn.torg.cen.domain.SourceRef;

import java.io.Serial;
import java.util.Objects;
import java.util.Set;

/**
 * The AI assistant refused or failed a request of an editor (ADR-071); nothing was stored. The message names the reason
 * only, never content.
 */
public class AssistRefusedException extends RuntimeException {
    /** No AI service is configured. */
    public static final String UNAVAILABLE = "unavailable";
    /** An operative of the data has no consent to the AI processing (ADR-041). */
    public static final String CONSENT = "consent";
    /** The source object is gone or deleted, so there is nothing to write about. */
    public static final String NO_SOURCE = "no-source";
    /** The text to translate is empty. */
    public static final String EMPTY = "empty";
    /** The text to translate is longer than its field. */
    public static final String TOO_LONG = "input-too-large";
    /** The answer broke a rule of the articles, for example with an unknown link. */
    public static final String INVALID_OUTPUT = "invalid-output";

    @Serial
    private static final long serialVersionUID = 1L;

    private final String reason;
    private final transient Set<SourceRef> operatives;

    /**
     * @param reason     the reason, one of the constants or a failure of the AI service, for example {@code timeout}.
     * @param operatives the operatives without a consent; empty for the other reasons.
     */
    public AssistRefusedException(final String reason, final Set<SourceRef> operatives) {
        super("AI assistance refused: " + reason);
        this.reason = Objects.requireNonNull(reason, "reason");
        this.operatives = Set.copyOf(operatives);
    }

    /**
     * @param reason the reason.
     */
    public AssistRefusedException(final String reason) {
        this(reason, Set.of());
    }

    /**
     * @return the reason.
     */
    public String getReason() {
        return reason;
    }

    /**
     * @return the operatives without a consent.
     */
    public Set<SourceRef> getOperatives() {
        return operatives;
    }
}
