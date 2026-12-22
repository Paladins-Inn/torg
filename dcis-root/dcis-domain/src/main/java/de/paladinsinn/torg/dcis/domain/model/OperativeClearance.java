/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;

/**
 * DCIS rule: the Delphi Council security clearance of an operative is derived from the XP.
 *
 * <p>Operatives with less than {@value #BETA_XP} XP (including negative XP) hold clearance ALPHA.</p>
 *
 * @author klenkes74
 * @since 1.0.0
 */
public final class OperativeClearance {
    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private OperativeClearance() {
    }

    /** Minimum XP for clearance BETA. */
    public static final long BETA_XP = 50;
    /** Minimum XP for clearance GAMMA. */
    public static final long GAMMA_XP = 200;
    /** Minimum XP for clearance DELTA. */
    public static final long DELTA_XP = 500;
    /** Minimum XP for clearance OMEGA. */
    public static final long OMEGA_XP = 1000;

    /**
     * @param xp the accumulated XP.
     * @return the clearance level for the XP.
     */
    public static ClearanceLevel forXp(final long xp) {
        if (xp >= OMEGA_XP) {
            return ClearanceLevel.OMEGA;
        }
        if (xp >= DELTA_XP) {
            return ClearanceLevel.DELTA;
        }
        if (xp >= GAMMA_XP) {
            return ClearanceLevel.GAMMA;
        }
        if (xp >= BETA_XP) {
            return ClearanceLevel.BETA;
        }
        return ClearanceLevel.ALPHA;
    }
}
