/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import java.util.Set;
import java.util.UUID;

/**
 * What the caller saw of an arbitration before a decision about it. A judgment is refused if the claim, the parties, or
 * the present judgment are not the ones that the caller saw.
 *
 * @param claim    the statement of claim; {@code null} counts as empty.
 * @param parties  the user profiles of the parties; {@code null} counts as none.
 * @param judgment the present judgment; {@code null} or blank for an open arbitration.
 *
 * @author klenkes74
 * @since 4.2.0
 */
public record ArbitrationShown(String claim, Set<UUID> parties, String judgment) {
    /** Nothing was shown: it matches no arbitration. */
    public static final ArbitrationShown NOTHING = new ArbitrationShown(null, null, null);

    /**
     * Copies the parties.
     *
     * @param claim    the statement of claim.
     * @param parties  the user profiles of the parties.
     * @param judgment the present judgment.
     */
    public ArbitrationShown {
        parties = parties == null ? Set.of() : Set.copyOf(parties);
    }

    /**
     * @param arbitration the stored arbitration.
     * @return {@code true} if the arbitration has the claim, the parties, and the judgment that the caller saw.
     */
    public boolean matches(final Arbitration arbitration) {
        return text(claim).equals(text(arbitration.getClaim())) && parties.equals(arbitration.partyIds())
                && sameJudgment(arbitration);
    }

    /**
     * @param arbitration the stored arbitration.
     * @return {@code true} if the arbitration is open or has the judgment that the caller saw.
     */
    public boolean sameJudgment(final Arbitration arbitration) {
        return text(judgment).equals(text(arbitration.getJudgment()));
    }

    /** A form sends each line break as CR LF. */
    private static String text(final String value) {
        return value == null ? "" : value.replace("\r\n", "\n").strip();
    }
}
