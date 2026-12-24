/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

/**
 * The role of a user profile within an arbitration (ADR-060).
 *
 * @author klenkes74
 * @since 2.2.0
 */
public enum ArbitrationPartyRole {
    /** The user who raised the claim. */
    CLAIMANT,
    /** The user the claim is directed at, for example the challenged commander or judge. */
    RESPONDENT,
    /** A user who saw what happened. */
    WITNESS,
    /** A user who gives an expert opinion. */
    EXPERT,
    /** Any other user involved in the conflict, for example the affected users of an arbitration of an orga. */
    OTHER
}
