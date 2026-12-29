/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;

import java.util.UUID;

/**
 * The rating of a decision point is refused, because it would publish another long text than the caller read (ADR-062).
 *
 * @author klenkes74
 * @since 4.2.0
 */
public class LongTextChangedException extends ConcurrentChangeException {
    private static final long serialVersionUID = 1L;

    /**
     * @param decisionPoint the id of the decision point.
     */
    // Explicit constructor: it passes the kind of the data object to super(...), which Lombok cannot express.
    public LongTextChangedException(final UUID decisionPoint) {
        super(HistoryOwnerType.DECISION_POINT, decisionPoint);
    }
}
