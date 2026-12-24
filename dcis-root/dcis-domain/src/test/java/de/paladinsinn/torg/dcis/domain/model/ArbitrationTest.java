/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The data object arbitration (ADR-060): its life cycle, its judge, its parties, and its arbitration-blocklist.
 */
class ArbitrationTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-24T10:15:30Z"), ZoneOffset.UTC);
    private static final Clock LATER = Clock.fixed(Instant.parse("2026-12-25T08:00:00Z"), ZoneOffset.UTC);
    private static final UUID STARTER = UUID.fromString("90000000-0000-4000-8000-000000000001");
    private static final UUID CLAIMANT = UUID.fromString("90000000-0000-4000-8000-000000000002");
    private static final UUID RESPONDENT = UUID.fromString("90000000-0000-4000-8000-000000000003");
    private static final UUID JUDGE = UUID.fromString("90000000-0000-4000-8000-000000000004");
    private static final UUID OTHER = UUID.fromString("90000000-0000-4000-8000-000000000005");

    static Arbitration draft() {
        return Arbitration.builder()
                .name("SYN Arbitration")
                .subject(ArbitrationSubject.report(UUID.fromString("00000000-0000-4000-8000-0000000000f1")))
                .claim("SYN claim")
                .build();
    }

    private static Arbitration created() {
        return draft().asNew(STARTER, List.of(ArbitrationParty.of(CLAIMANT, ArbitrationPartyRole.CLAIMANT),
                ArbitrationParty.of(RESPONDENT, ArbitrationPartyRole.RESPONDENT)), CLOCK);
    }

    @Test
    void asNewGivesAFreshIdTheStarterAndThePartiesButNoJudgeJudgmentOrBlocklist() {
        Arbitration stored = draft().toBuilder().id(UUID.randomUUID()).version(4).judge(JUDGE).judgeName("SYN Judge")
                .judgeAssignedAt(OffsetDateTime.now(CLOCK)).judgment("SYN judgment").startedByName("SYN")
                .party(ArbitrationParty.builder().profile(OTHER).name("SYN Other").role(ArbitrationPartyRole.OTHER)
                        .build())
                .block(ArbitrationBlock.of(CLAIMANT, RESPONDENT, JUDGE)).deleted(OffsetDateTime.now(CLOCK)).build();

        Arbitration result = stored.asNew(STARTER, List.of(ArbitrationParty.builder().profile(CLAIMANT)
                .name("SYN Claimant").role(ArbitrationPartyRole.CLAIMANT).build()), LATER);

        assertThat(result.getId()).isNotNull().isNotEqualTo(stored.getId());
        assertThat(result.getVersion()).isNull();
        assertThat(result.getJudge()).isNull();
        assertThat(result.getJudgeName()).isNull();
        assertThat(result.getJudgeAssignedAt()).isNull();
        assertThat(result.getJudgment()).isNull();
        assertThat(result.getStartedBy()).isEqualTo(STARTER);
        assertThat(result.getStartedByName()).isNull();
        assertThat(result.getParties()).extracting(ArbitrationParty::getProfile, ArbitrationParty::getName)
                .containsExactly(org.assertj.core.groups.Tuple.tuple(CLAIMANT, null));
        assertThat(result.getBlocklist()).isEmpty();
        assertThat(result.getCreated()).isEqualTo(OffsetDateTime.now(LATER));
        assertThat(result.getModified()).isEqualTo(OffsetDateTime.now(LATER));
        assertThat(result.isDeleted()).isFalse();
        assertThat(result.isActive()).isTrue();
        assertThat(result.getName()).isEqualTo("SYN Arbitration");
        assertThat(result.toString()).contains("SYN Arbitration");
    }

    @Test
    void detailsChangeNameClaimAndPartiesOnly() {
        Arbitration stored = created().withJudge(JUDGE, CLOCK).conclude("SYN judgment", CLOCK);
        Arbitration changes = draft().toBuilder().name("SYN Renamed").claim("SYN new claim")
                .subject(ArbitrationSubject.debrief(UUID.randomUUID())).judge(OTHER).judgment("other")
                .party(ArbitrationParty.builder().profile(OTHER).name("SYN").role(ArbitrationPartyRole.WITNESS)
                        .build()).build();

        Arbitration result = stored.withDetailsOf(changes, LATER);

        assertThat(result.getName()).isEqualTo("SYN Renamed");
        assertThat(result.getClaim()).isEqualTo("SYN new claim");
        assertThat(result.getParties()).extracting(ArbitrationParty::getProfile).containsExactly(OTHER);
        assertThat(result.getParties()).extracting(ArbitrationParty::getName).containsOnlyNulls();
        assertThat(result.getSubject()).isEqualTo(stored.getSubject());
        assertThat(result.getJudge()).isEqualTo(JUDGE);
        assertThat(result.getJudgment()).isEqualTo("SYN judgment");
        assertThat(result.getModified()).isEqualTo(OffsetDateTime.now(LATER));
    }

    @Test
    void aJudgmentConcludesTheArbitration() {
        Arbitration result = created().conclude("SYN judgment", LATER);

        assertThat(result.isConcluded()).isTrue();
        assertThat(result.isActive()).isFalse();
        assertThat(result.getModified()).isEqualTo(OffsetDateTime.now(LATER));
        assertThat(created().conclude("  ", LATER).isConcluded()).isFalse();
    }

    @Test
    void theJudgeAndTheTimeOfTheAssignmentChangeTogether() {
        Arbitration assigned = created().toBuilder().judgeName("old").build().withJudge(JUDGE, LATER);

        assertThat(assigned.getJudge()).isEqualTo(JUDGE);
        assertThat(assigned.getJudgeName()).isNull();
        assertThat(assigned.getJudgeAssignedAt()).isEqualTo(OffsetDateTime.now(LATER));
        assertThat(assigned.isPresidedBy(JUDGE)).isTrue();
        assertThat(assigned.isPresidedBy(OTHER)).isFalse();
        assertThat(assigned.isPresidedBy(null)).isFalse();

        Arbitration released = assigned.toBuilder().judgeName("SYN Judge").build().withoutJudge(LATER);

        assertThat(released.getJudge()).isNull();
        assertThat(released.getJudgeName()).isNull();
        assertThat(released.getJudgeAssignedAt()).isNull();
        assertThat(released.isPresidedBy(JUDGE)).isFalse();
        assertThat(released.isPresidedBy(null)).isFalse();
    }

    @Test
    void theBlocklistHoldsEachPairOnceInEitherOrder() {
        Arbitration result = created().withBlock(ArbitrationBlock.of(RESPONDENT, CLAIMANT, JUDGE), LATER);

        assertThat(result.getBlocklist()).hasSize(1);
        assertThat(result.block(CLAIMANT, RESPONDENT)).isPresent();
        assertThat(result.block(RESPONDENT, CLAIMANT)).isPresent();
        assertThat(result.block(CLAIMANT, OTHER)).isEmpty();
        assertThat(result.withBlock(ArbitrationBlock.of(CLAIMANT, RESPONDENT, OTHER), CLOCK)).isSameAs(result);

        Arbitration removed = result.withBlock(ArbitrationBlock.of(CLAIMANT, OTHER, JUDGE), CLOCK)
                .withoutBlock(RESPONDENT, CLAIMANT, CLOCK);

        assertThat(removed.getBlocklist()).containsExactly(ArbitrationBlock.of(CLAIMANT, OTHER, null));
        assertThat(removed.getModified()).isEqualTo(OffsetDateTime.now(CLOCK));
    }

    @Test
    void partiesStarterAndLifecycle() {
        Arbitration arbitration = created();

        assertThat(arbitration.partyIds()).containsExactly(CLAIMANT, RESPONDENT);
        assertThat(arbitration.isParty(CLAIMANT)).isTrue();
        assertThat(arbitration.isParty(OTHER)).isFalse();
        assertThat(arbitration.isParty(null)).isFalse();
        assertThat(arbitration.isStartedBy(STARTER)).isTrue();
        assertThat(arbitration.isStartedBy(OTHER)).isFalse();
        assertThat(arbitration.toBuilder().startedBy(null).build().isStartedBy(null)).isFalse();

        Arbitration deleted = arbitration.delete(LATER);

        assertThat(deleted.isDeleted()).isTrue();
        assertThat(deleted.isActive()).isFalse();
        assertThat(deleted.getDeleted()).isEqualTo(OffsetDateTime.now(LATER));
        assertThat(deleted.restore(LATER).isDeleted()).isFalse();
        assertThat(deleted.restore(LATER).isActive()).isTrue();
        assertThat(deleted).isEqualTo(arbitration).hasSameHashCodeAs(arbitration);
    }

    @Test
    void aPartyEqualsAnotherOfTheSameProfile() {
        ArbitrationParty party = ArbitrationParty.of(CLAIMANT, ArbitrationPartyRole.CLAIMANT);

        assertThat(party).isEqualTo(ArbitrationParty.of(CLAIMANT, ArbitrationPartyRole.WITNESS))
                .hasSameHashCodeAs(ArbitrationParty.of(CLAIMANT, ArbitrationPartyRole.WITNESS))
                .isNotEqualTo(ArbitrationParty.of(OTHER, ArbitrationPartyRole.CLAIMANT));
        assertThat(party.toString()).contains(CLAIMANT.toString());
    }
}
