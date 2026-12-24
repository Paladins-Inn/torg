/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The rule of the preceding judge (ADR-060): conflicts and the judge who has gone longest without an assignment.
 */
class JudgeAssignmentPolicyTest {
    private static final UUID CLAIMANT = UUID.fromString("90000000-0000-4000-8000-000000000001");
    private static final UUID RESPONDENT = UUID.fromString("90000000-0000-4000-8000-000000000002");
    private static final UUID JUDGE_1 = UUID.fromString("90000000-0000-4000-8000-0000000000a1");
    private static final UUID JUDGE_2 = UUID.fromString("90000000-0000-4000-8000-0000000000a2");
    private static final UUID JUDGE_3 = UUID.fromString("90000000-0000-4000-8000-0000000000a3");
    private static final OffsetDateTime T1 = OffsetDateTime.parse("2026-12-01T10:00:00Z");
    private static final OffsetDateTime T2 = OffsetDateTime.parse("2026-12-02T10:00:00Z");

    private final JudgeAssignmentPolicy policy = new JudgeAssignmentPolicy();

    private static Arbitration arbitration() {
        return ArbitrationTest.draft().toBuilder()
                .party(ArbitrationParty.of(CLAIMANT, ArbitrationPartyRole.CLAIMANT))
                .party(ArbitrationParty.of(RESPONDENT, ArbitrationPartyRole.RESPONDENT))
                .build();
    }

    private static UserProfile profile(final UUID id, final UUID... blacklist) {
        return UserProfile.builder().id(id).blacklist(Set.of(blacklist)).build();
    }

    private static List<UserProfile> parties(final UUID... blacklistOfClaimant) {
        return List.of(profile(CLAIMANT, blacklistOfClaimant), profile(RESPONDENT));
    }

    @Test
    void aJudgeWithoutConflictsIsNotBarred() {
        assertThat(policy.isBarred(JUDGE_1, arbitration(), parties(),
                List.of(ArbitrationBlock.of(JUDGE_1, JUDGE_2, null)))).isFalse();
    }

    @Test
    void aPartyIsBarred() {
        assertThat(policy.isBarred(CLAIMANT, arbitration(), parties(), List.of())).isTrue();
    }

    @Test
    void aJudgeOnTheBlacklistOfAPartyIsBarred() {
        assertThat(policy.isBarred(JUDGE_1, arbitration(), parties(JUDGE_1), List.of())).isTrue();
    }

    @Test
    void aJudgeWhoFormsABlockedPairWithAPartyIsBarred() {
        assertThat(policy.isBarred(JUDGE_1, arbitration(), parties(),
                List.of(ArbitrationBlock.of(RESPONDENT, JUDGE_1, null)))).isTrue();
    }

    @Test
    void judgesWhoWereNeverAssignedComeFirstThenTheOldestAssignmentThenTheId() {
        Arbitration arbitration = arbitration();

        assertThat(policy.choose(arbitration, List.of(JUDGE_3, JUDGE_2, JUDGE_1), parties(), List.of(),
                Map.of(JUDGE_1, T1), null)).contains(JUDGE_2);
        assertThat(policy.choose(arbitration, List.of(JUDGE_1, JUDGE_2), parties(), List.of(),
                Map.of(JUDGE_1, T2, JUDGE_2, T1), null)).contains(JUDGE_2);
        assertThat(policy.choose(arbitration, List.of(JUDGE_2, JUDGE_1), parties(), List.of(),
                Map.of(JUDGE_1, T1, JUDGE_2, T1.withOffsetSameInstant(ZoneOffset.ofHours(2))), null))
                .contains(JUDGE_1);
    }

    @Test
    void theExcludedTheBarredAndMissingJudgesNeverGetTheCase() {
        assertThat(policy.choose(arbitration(), Arrays.asList(JUDGE_1, null, CLAIMANT, JUDGE_2, JUDGE_2),
                parties(JUDGE_2), List.of(), Map.of(), JUDGE_1)).isEmpty();
        assertThat(policy.choose(arbitration(), List.of(JUDGE_1, JUDGE_3), parties(), List.of(), Map.of(), JUDGE_1))
                .contains(JUDGE_3);
    }
}
