/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubjectType;

import java.util.UUID;

/**
 * The subject of a new arbitration does not exist or is deleted: the debrief, the report, the arbitration of a
 * challenged judge, or the challenged entry of an arbitration-blocklist (ADR-060).
 *
 * @author klenkes74
 * @since 2.2.0
 */
public class ArbitrationSubjectNotFoundException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /**
     * @param type the type of the subject.
     * @param id   the id of the subject.
     */
    // Explicit constructor: it computes the message and passes it to super(...), which Lombok cannot express.
    public ArbitrationSubjectNotFoundException(final ArbitrationSubjectType type, final UUID id) {
        super("Subject of the arbitration not found. type=" + type + ", id=" + id);
    }
}
