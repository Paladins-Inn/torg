/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.event;

/**
 * What happened to the consent to the naming of an operative in Core Earth News (ADR-041). Each change writes a legal
 * entry into the history of the operative (ADR-053). The reason of an end never leaves the DCIS.
 *
 * @author klenkes74
 * @since 4.2.0
 */
public enum NewsConsentChange {
    /** The handler consented. */
    GRANTED,
    /** The handler confirmed a new version of the declaration. */
    RENEWED,
    /** The handler withdrew the consent. */
    WITHDRAWN,
    /** An admin withdrew the consent on request of the handler. */
    WITHDRAWN_ON_REQUEST,
    /** The operative was assigned to another handler. */
    ENDED_BY_ASSIGNMENT,
    /** The operative was deleted by pseudonymizing it, by a user or by the purge of the user profile. */
    ENDED_BY_DELETION,
    /** The account of the handler was closed. */
    ENDED_BY_CLOSING;

    /**
     * @return {@code true} if the operative has no consent after this change.
     */
    public boolean isEnd() {
        return this != GRANTED && this != RENEWED;
    }
}
