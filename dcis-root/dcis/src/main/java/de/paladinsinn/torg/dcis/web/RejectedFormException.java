/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

/**
 * A form of the UI is rejected before it is processed: the request came from another site, or the faction of the
 * session changed since the form was shown (ADR-043).
 */
public class RejectedFormException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /** Why the form is rejected. */
    public enum Reason {
        /** A browser sent the request on behalf of another site. */
        CROSS_SITE,
        /** The form names no faction, or another one than the session. */
        FACTION_CHANGED
    }

    private final Reason reason;

    /**
     * @param reason why the form is rejected.
     */
    // Explicit constructor: it computes the message and passes it to super(...), which Lombok cannot express.
    public RejectedFormException(final Reason reason) {
        super("Form rejected. reason=" + reason);
        this.reason = reason;
    }

    /**
     * @return why the form is rejected.
     */
    public Reason reason() {
        return reason;
    }
}
