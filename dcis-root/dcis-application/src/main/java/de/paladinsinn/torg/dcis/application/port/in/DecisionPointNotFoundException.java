/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.UUID;

/**
 * The decision point does not exist, is deleted, or the caller may not see it; an unrated decision point looks exactly
 * like a missing one to every caller who may not read it (ADR-062).
 *
 * @author klenkes74
 * @since 2.1.1
 */
public class DecisionPointNotFoundException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /** The id of the decision point. */
    private final UUID id;

    /**
     * @param id the id of the decision point.
     */
    // Explicit constructor: it computes the message and passes it to super(...), which Lombok cannot express.
    public DecisionPointNotFoundException(final UUID id) {
        super("Decision point not found. decisionPoint=" + id);
        this.id = id;
    }

    /**
     * @return the id of the decision point.
     */
    public UUID getId() {
        return id;
    }
}
