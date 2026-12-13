/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.model;

/**
 * The degrees of success of a Torg Eternity test, e.g. the outcome of a mission.
 *
 * <p>Generic Torg vocabulary shared with the DCIS (ADR-033).</p>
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
