/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * DCIS rule for the data of an arbitration (ADR-060).
 *
 * <p>The name has 1 to {@value #NAME_MAX_LENGTH} characters, the claim 1 to {@value #TEXT_MAX_LENGTH}, and the
 * optional judgment at most {@value #TEXT_MAX_LENGTH}. The subject is complete: a type and an id, and two different
 * user profiles for a blocklist entry. Every party names a user profile and a role. The preceding judge is no party.
 * Every entry of the arbitration-blocklist names two different parties. Whether the user profiles exist is checked by
 * the use case. Validated in the use case per constitution §I.</p>
 *
 * @author klenkes74
 * @since 2.2.0
 */
public class ArbitrationPolicy {
    /** Maximum length of the name. */
    public static final int NAME_MAX_LENGTH = 100;
    /** Maximum length of the claim and of the judgment. */
    public static final int TEXT_MAX_LENGTH = 5000;

    /** The preceding judge is a party of the arbitration. */
    public static final String JUDGE_IS_PARTY = "violation.judge-is-party";
    /** An entry of the arbitration-blocklist names the same user profile twice. */
    public static final String BLOCK_SELF = "violation.block-self";
    /** An entry of the arbitration-blocklist names a user profile that is no party (args the two profiles). */
    public static final String BLOCK_NOT_PARTY = "violation.block-not-party";
    /** The user profile does not hold the role {@code JUDGE}, or it is deactivated. */
    public static final String NOT_A_JUDGE = "violation.not-a-judge";
    /** The challenged arbitration has no preceding judge. */
    public static final String NO_JUDGE = "violation.no-judge";
    /** The arbitration is concluded; the change needs an active arbitration. */
    public static final String CONCLUDED = "violation.arbitration-concluded";

    /**
     * @param arbitration the arbitration to check.
     * @return the violations found as translatable codes; empty if the arbitration is valid.
     */
    public List<Violation> violationsOf(final Arbitration arbitration) {
        List<Violation> result = new ArrayList<>();
        text(result, "name", arbitration.getName(), NAME_MAX_LENGTH, true);
        text(result, "claim", arbitration.getClaim(), TEXT_MAX_LENGTH, true);
        text(result, "judgment", arbitration.getJudgment(), TEXT_MAX_LENGTH, false);
        if (arbitration.getSubject() == null || !arbitration.getSubject().isComplete()) {
            result.add(Violation.of("subject", Violation.REQUIRED));
        }
        for (ArbitrationParty party : arbitration.getParties()) {
            if (party.getProfile() == null) {
                result.add(Violation.of("parties", Violation.REQUIRED));
            } else if (party.getRole() == null) {
                result.add(Violation.of("parties[" + party.getProfile() + "].role", Violation.REQUIRED));
            }
        }
        if (arbitration.getJudge() != null && arbitration.isParty(arbitration.getJudge())) {
            result.add(Violation.of("judge", JUDGE_IS_PARTY));
        }
        Set<UUID> parties = arbitration.partyIds();
        for (ArbitrationBlock block : arbitration.getBlocklist()) {
            if (block.first() == null || block.second() == null) {
                result.add(Violation.of("blocklist", Violation.REQUIRED));
            } else if (block.first().equals(block.second())) {
                result.add(Violation.of("blocklist", BLOCK_SELF));
            } else if (!parties.contains(block.first()) || !parties.contains(block.second())) {
                result.add(Violation.of("blocklist", BLOCK_NOT_PARTY, block.first(), block.second()));
            }
        }
        return List.copyOf(result);
    }

    private static void text(
            final List<Violation> result, final String field, final String value, final int maxLength,
            final boolean mandatory) {
        if (value == null || value.isBlank()) {
            if (mandatory) {
                result.add(Violation.of(field, Violation.REQUIRED));
            }
        } else if (value.length() > maxLength) {
            result.add(Violation.of(field, Violation.LENGTH, 1, maxLength));
        }
    }
}
