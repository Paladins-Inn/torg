/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

/** There is no campaign: the data load has not brought it yet (ADR-062). */
public class CampaignNotFoundException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /** Creates the exception. */
    public CampaignNotFoundException() {
        super("The campaign does not exist.");
    }
}
