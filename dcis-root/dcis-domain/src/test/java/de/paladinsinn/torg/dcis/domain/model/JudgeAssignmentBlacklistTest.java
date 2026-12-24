/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** The blacklist counts in both directions (ADR-060). */
class JudgeAssignmentBlacklistTest {
    private static final UUID CLAIMANT = UUID.fromString("90000000-0000-4000-8000-000000000001");
    private static final UUID RESPONDENT = UUID.fromString("90000000-0000-4000-8000-000000000002");
    private static final UUID JUDGE_1 = UUID.fromString("90000000-0000-4000-8000-0000000000a1");
    private static final UUID JUDGE_2 = UUID.fromString("90000000-0000-4000-8000-0000000000a2");

    private final JudgeAssignmentPolicy policy = new JudgeAssignmentPolicy();

    private static Arbitration arbitration() {
        return ArbitrationTest.draft().toBuilder()
                .party(ArbitrationParty.of(CLAIMANT, ArbitrationPartyRole.CLAIMANT))
                .party(ArbitrationParty.of(RESPONDENT, ArbitrationPartyRole.RESPONDENT))
                .build();
    }

    private static List<UserProfile> parties() {
        return List.of(UserProfile.builder().id(CLAIMANT).blacklist(Set.of()).build(),
                UserProfile.builder().id(RESPONDENT).blacklist(Set.of()).build());
    }

    @Test
    void aPartyOnTheBlacklistOfTheJudgeBarsTheJudge() {
        assertThat(policy.isBarred(JUDGE_1, arbitration(), parties(), List.of(), Set.of(RESPONDENT))).isTrue();
        assertThat(policy.isBarred(JUDGE_1, arbitration(), parties(), List.of(), Set.of(UUID.randomUUID()))).isFalse();
        assertThat(policy.isBarred(JUDGE_1, arbitration(), parties(), List.of())).isFalse();
    }

    @Test
    void theChoiceLeavesOutAJudgeWithAPartyOnTheOwnBlacklist() {
        Map<UUID, UserProfile> judges = Map.of(
                JUDGE_1, UserProfile.builder().id(JUDGE_1).blacklist(Set.of(CLAIMANT)).build(),
                JUDGE_2, UserProfile.builder().id(JUDGE_2).blacklist(Set.of()).build());

        assertThat(policy.choose(arbitration(), List.of(JUDGE_1, JUDGE_2), parties(), List.of(), Map.of(), null,
                judges)).contains(JUDGE_2);
        assertThat(policy.choose(arbitration(), List.of(JUDGE_1), parties(), List.of(), Map.of(), null,
                Map.of())).contains(JUDGE_1);
        assertThat(policy.choose(arbitration(), List.of(JUDGE_1), parties(), List.of(), Map.of(), null,
                judges)).isEmpty();
    }

    @Test
    void theStandingConflictCountsThePartyAndTheBlocklistButNoBlacklist() {
        assertThat(policy.hasStandingConflict(CLAIMANT, arbitration(), List.of())).isTrue();
        assertThat(policy.hasStandingConflict(JUDGE_1, arbitration(),
                List.of(ArbitrationBlock.of(RESPONDENT, JUDGE_1, null)))).isTrue();
        assertThat(policy.hasStandingConflict(JUDGE_1, arbitration(),
                List.of(ArbitrationBlock.of(JUDGE_2, JUDGE_1, null)))).isFalse();
        assertThat(policy.hasStandingConflict(JUDGE_1, arbitration(), List.of())).isFalse();
    }
}
