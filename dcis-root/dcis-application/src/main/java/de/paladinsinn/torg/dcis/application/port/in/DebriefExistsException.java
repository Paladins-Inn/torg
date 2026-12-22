/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.UUID;

/**
 * The briefing has a debrief already, deleted ones included; a briefing has at most one debrief.
 *
 * @author klenkes74
 * @since 2.0.1
 */
public class DebriefExistsException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /**
     * @param briefing the id of the briefing.
     */
    // Explicit constructor: it computes the message and passes it to super(...), which Lombok cannot express.
    public DebriefExistsException(final UUID briefing) {
        super("The briefing has a debrief already. briefing=" + briefing);
    }
}
