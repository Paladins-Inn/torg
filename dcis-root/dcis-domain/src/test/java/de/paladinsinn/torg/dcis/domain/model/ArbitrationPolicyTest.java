/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The rule for the data of an arbitration (ADR-060).
 */
class ArbitrationPolicyTest {
    private static final UUID A = UUID.fromString("90000000-0000-4000-8000-000000000001");
    private static final UUID B = UUID.fromString("90000000-0000-4000-8000-000000000002");
    private static final UUID C = UUID.fromString("90000000-0000-4000-8000-000000000003");
    /** No party; its id is smaller than the ids of the parties by {@link UUID#compareTo}. */
    private static final UUID SMALL = UUID.fromString("80000000-0000-4000-8000-000000000001");

    private final ArbitrationPolicy policy = new ArbitrationPolicy();

    private static Arbitration valid() {
        return ArbitrationTest.draft().toBuilder()
                .party(ArbitrationParty.of(A, ArbitrationPartyRole.CLAIMANT))
                .party(ArbitrationParty.of(B, ArbitrationPartyRole.RESPONDENT))
                .build();
    }

    @Test
    void aValidArbitrationHasNoViolations() {
        assertThat(policy.violationsOf(valid())).isEmpty();
        assertThat(policy.violationsOf(valid().toBuilder().judgment("SYN judgment").judge(C)
                .block(ArbitrationBlock.of(A, B, C)).build())).isEmpty();
    }

    @Test
    void nameClaimAndSubjectAreMandatory() {
        assertThat(policy.violationsOf(valid().toBuilder().name(" ").claim(null).subject(null).build()))
                .containsExactly(Violation.of("name", Violation.REQUIRED), Violation.of("claim", Violation.REQUIRED),
                        Violation.of("subject", Violation.REQUIRED));
        assertThat(policy.violationsOf(valid().toBuilder().name(null).claim(" ")
                .subject(ArbitrationSubject.blocklistEntry(A, B, B)).build()))
                .containsExactly(Violation.of("name", Violation.REQUIRED), Violation.of("claim", Violation.REQUIRED),
                        Violation.of("subject", Violation.REQUIRED));
    }

    @Test
    void textsHaveAMaximumLength() {
        assertThat(policy.violationsOf(valid().toBuilder()
                .name("x".repeat(ArbitrationPolicy.NAME_MAX_LENGTH + 1))
                .claim("x".repeat(ArbitrationPolicy.TEXT_MAX_LENGTH + 1))
                .judgment("x".repeat(ArbitrationPolicy.TEXT_MAX_LENGTH + 1)).build()))
                .containsExactly(Violation.of("name", Violation.LENGTH, 1, ArbitrationPolicy.NAME_MAX_LENGTH),
                        Violation.of("claim", Violation.LENGTH, 1, ArbitrationPolicy.TEXT_MAX_LENGTH),
                        Violation.of("judgment", Violation.LENGTH, 1, ArbitrationPolicy.TEXT_MAX_LENGTH));
        assertThat(policy.violationsOf(valid().toBuilder().judgment(" ").build())).isEmpty();
    }

    @Test
    void everyPartyNamesAProfileAndARole() {
        assertThat(policy.violationsOf(valid().toBuilder()
                .party(ArbitrationParty.of(null, ArbitrationPartyRole.OTHER))
                .party(ArbitrationParty.of(C, null)).build()))
                .containsExactly(Violation.of("parties", Violation.REQUIRED),
                        Violation.of("parties[" + C + "].role", Violation.REQUIRED));
    }

    @Test
    void theJudgeIsNoParty() {
        assertThat(policy.violationsOf(valid().toBuilder().judge(A).build()))
                .containsExactly(Violation.of("judge", ArbitrationPolicy.JUDGE_IS_PARTY));
    }

    @Test
    void everyBlockNamesTwoDifferentParties() {
        assertThat(policy.violationsOf(valid().toBuilder()
                .block(ArbitrationBlock.of(null, A, null))
                .block(ArbitrationBlock.of(B, null, null))
                .block(ArbitrationBlock.of(A, A, null))
                .block(ArbitrationBlock.of(A, C, null))
                .block(ArbitrationBlock.of(C, B, null))
                .block(ArbitrationBlock.of(B, SMALL, null)).build()))
                .containsExactly(Violation.of("blocklist", Violation.REQUIRED),
                        Violation.of("blocklist", Violation.REQUIRED),
                        Violation.of("blocklist", ArbitrationPolicy.BLOCK_SELF),
                        Violation.of("blocklist", ArbitrationPolicy.BLOCK_NOT_PARTY, A, C),
                        Violation.of("blocklist", ArbitrationPolicy.BLOCK_NOT_PARTY, B, C),
                        Violation.of("blocklist", ArbitrationPolicy.BLOCK_NOT_PARTY, SMALL, B));
    }
}
