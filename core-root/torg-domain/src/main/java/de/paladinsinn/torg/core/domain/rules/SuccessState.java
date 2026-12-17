/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.domain.rules;

/**
 * The degrees of success of a Torg Eternity test, e.g. the outcome of a mission.
 *
 * <p>Part of the Torg rules kernel (ADR-033), shared by the Torg Codex, DCIS, and Torgen.</p>
 */
public enum SuccessState {
    /** Not (yet) rated. */
    NONE,
    /** The test failed. */
    FAILED,
    /** Standard success. */
    SUCCESS,
    /** Good success. */
    GOOD,
    /** Outstanding success. */
    OUTSTANDING
}
