/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The Core Earth Date (CED) of a source object (ADR-065): where it comes from, and when a new one is no news for an
 * editor.
 */
class CoreEarthDateTest {
    private static final LocalDate DAY = LocalDate.of(2018, 3, 5);
    private static final LocalDate CAMPAIGN = LocalDate.of(2018, 3, 31);
    private static final SourceObject UNDATED = SourceObject.builder()
            .ref(new SourceRef(SourceKind.MISSION, new UUID(0, 1))).version(1).name("SYN").build();
    private static final SourceObject DATED = UNDATED.toBuilder().ced(DAY).build();
    private static final SourceObject ASSIGNED = UNDATED.toBuilder().ced(CAMPAIGN).cedAssigned(true).build();

    @Test
    void theCedOfTheDcisComesFirstThenTheStoredOneThenThatOfTheCampaign() {
        assertThat(DATED.dated(ASSIGNED, CAMPAIGN)).isSameAs(DATED);
        assertThat(UNDATED.dated(DATED, CAMPAIGN)).isEqualTo(DATED);
        assertThat(UNDATED.dated(ASSIGNED, DAY)).isEqualTo(ASSIGNED);
        assertThat(UNDATED.dated(UNDATED, CAMPAIGN)).isEqualTo(ASSIGNED);
        assertThat(UNDATED.dated(null, CAMPAIGN)).isEqualTo(ASSIGNED);
    }

    @Test
    void onlyTheFirstCedOfTheDcisIsNoNews() {
        SourceObject next = DATED.toBuilder().version(2).modified(Instant.EPOCH).build();

        assertThat(next.onlyFillsCed(UNDATED)).isTrue();
        assertThat(next.onlyFillsCed(ASSIGNED)).isTrue();
        assertThat(ASSIGNED.toBuilder().cedAssigned(false).build().onlyFillsCed(ASSIGNED)).isTrue();
        assertThat(ASSIGNED.toBuilder().version(2).build().onlyFillsCed(ASSIGNED)).isFalse();
        assertThat(next.toBuilder().ced(CAMPAIGN).build().onlyFillsCed(DATED)).isFalse();
        assertThat(next.toBuilder().name("SYN renamed").build().onlyFillsCed(ASSIGNED)).isFalse();
    }

    @Test
    void theCedCountsForTheFingerprint() {
        assertThat(UNDATED.fingerprint()).isNotEqualTo(DATED.fingerprint());
        assertThat(ASSIGNED.fingerprint()).isNotEqualTo(ASSIGNED.toBuilder().cedAssigned(false).build().fingerprint());
    }

    @Test
    void aCampaignNeedsItsSlugAndItsDay() {
        assertThat(new Campaign(Campaign.ONLY_SLUG, 0, DAY).ced()).isEqualTo(DAY).isAfter(Campaign.START);
        assertThatThrownBy(() -> new Campaign(null, 0, DAY)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new Campaign(Campaign.ONLY_SLUG, 0, null)).isInstanceOf(NullPointerException.class);
    }
}
