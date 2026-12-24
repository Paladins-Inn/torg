/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.UUID;

/**
 * The judge that an admin assigns by hand is barred from the arbitration (ADR-060). The exception names no reason, so
 * the answer reveals neither a blacklist nor an entry of an arbitration-blocklist.
 *
 * @author klenkes74
 * @since 2.2.0
 */
public class ArbitrationJudgeConflictException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /**
     * @param arbitration the id of the arbitration.
     */
    // Explicit constructor: it computes the message and passes it to super(...), which Lombok cannot express.
    public ArbitrationJudgeConflictException(final UUID arbitration) {
        super("The judge is barred from the arbitration. arbitration=" + arbitration);
    }
}
