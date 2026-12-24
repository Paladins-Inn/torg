/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The value types of the arbitrations (ADR-060): the blocklist entry and the subject.
 */
class ArbitrationValuesTest {
    private static final UUID SMALL = UUID.fromString("90000000-0000-4000-8000-000000000001");
    private static final UUID GREAT = UUID.fromString("90000000-0000-4000-8000-000000000002");
    private static final UUID OTHER = UUID.fromString("90000000-0000-4000-8000-000000000003");
    private static final UUID ID = UUID.fromString("00000000-0000-4000-8000-0000000000a1");

    @Test
    void aBlockStoresThePairInCanonicalOrderAndIgnoresWhoAddedIt() {
        ArbitrationBlock block = ArbitrationBlock.of(GREAT, SMALL, OTHER);

        assertThat(block.first()).isEqualTo(SMALL);
        assertThat(block.second()).isEqualTo(GREAT);
        assertThat(block.addedBy()).isEqualTo(OTHER);
        assertThat(block).isEqualTo(ArbitrationBlock.of(SMALL, GREAT, null))
                .hasSameHashCodeAs(ArbitrationBlock.of(SMALL, GREAT, null))
                .isNotEqualTo(ArbitrationBlock.of(SMALL, OTHER, null))
                .isNotEqualTo(ArbitrationBlock.of(OTHER, GREAT, null))
                .isNotEqualTo("no block");
        assertThat(block.isPair(GREAT, SMALL)).isTrue();
        assertThat(block.isPair(SMALL, OTHER)).isFalse();
    }

    @Test
    void aBlockWithAMissingProfileKeepsItsOrder() {
        assertThat(ArbitrationBlock.of(null, SMALL, null).second()).isEqualTo(SMALL);
        assertThat(ArbitrationBlock.of(GREAT, null, null).first()).isEqualTo(GREAT);
        assertThat(ArbitrationBlock.of(SMALL, GREAT, null).first()).isEqualTo(SMALL);
    }

    @Test
    void aBlockNamesTheOtherProfileOfThePair() {
        ArbitrationBlock block = ArbitrationBlock.of(SMALL, GREAT, null);

        assertThat(block.involves(SMALL)).isTrue();
        assertThat(block.involves(GREAT)).isTrue();
        assertThat(block.involves(OTHER)).isFalse();
        assertThat(block.involves(null)).isFalse();
        assertThat(block.other(SMALL)).isEqualTo(GREAT);
        assertThat(block.other(GREAT)).isEqualTo(SMALL);
        assertThat(block.other(OTHER)).isNull();
    }

    @Test
    void theFactoriesOfTheSubjectsSetTheirType() {
        assertThat(ArbitrationSubject.debrief(ID)).isEqualTo(
                new ArbitrationSubject(ArbitrationSubjectType.DEBRIEF, ID, null, null));
        assertThat(ArbitrationSubject.report(ID).type()).isEqualTo(ArbitrationSubjectType.REPORT);
        assertThat(ArbitrationSubject.judge(ID).type()).isEqualTo(ArbitrationSubjectType.JUDGE);
        assertThat(ArbitrationSubject.blocklistEntry(ID, SMALL, GREAT)).isEqualTo(
                new ArbitrationSubject(ArbitrationSubjectType.BLOCKLIST_ENTRY, ID, SMALL, GREAT));
    }

    @Test
    void aSubjectIsCompleteWithTypeIdAndForABlocklistEntryTwoDifferentProfiles() {
        assertThat(ArbitrationSubject.report(ID).isComplete()).isTrue();
        assertThat(ArbitrationSubject.report(null).isComplete()).isFalse();
        assertThat(new ArbitrationSubject(null, ID, null, null).isComplete()).isFalse();
        assertThat(ArbitrationSubject.blocklistEntry(ID, SMALL, GREAT).isComplete()).isTrue();
        assertThat(ArbitrationSubject.blocklistEntry(ID, SMALL, SMALL).isComplete()).isFalse();
        assertThat(ArbitrationSubject.blocklistEntry(ID, null, GREAT).isComplete()).isFalse();
        assertThat(ArbitrationSubject.blocklistEntry(ID, SMALL, null).isComplete()).isFalse();
    }

    @Test
    void everyRoleAndSubjectTypeIsKnown() {
        assertThat(ArbitrationPartyRole.values()).containsExactly(ArbitrationPartyRole.CLAIMANT,
                ArbitrationPartyRole.RESPONDENT, ArbitrationPartyRole.WITNESS, ArbitrationPartyRole.EXPERT,
                ArbitrationPartyRole.OTHER);
        assertThat(ArbitrationSubjectType.valueOf("BLOCKLIST_ENTRY")).isEqualTo(ArbitrationSubjectType.BLOCKLIST_ENTRY);
        assertThat(ArbitrationSubjectType.values()).hasSize(4);
    }
}
