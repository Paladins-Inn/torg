/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import de.paladinsinn.torg.codex.domain.model.ClearanceLevel;
import de.paladinsinn.torg.codex.domain.model.CosmReference;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OperativeTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-12T10:15:30Z"), ZoneOffset.UTC);
    private static final OffsetDateTime NOW = OffsetDateTime.now(CLOCK);

    @Test
    void newOperativeBelongsToTheNamespaceWithDefaults() {
        Operative operative = Operative.newFor("klenkes74", CLOCK);

        assertThat(operative.getId()).isNotNull();
        assertThat(operative.getNameSpace()).isEqualTo("klenkes74");
        assertThat(operative.getCreated()).isEqualTo(NOW);
        assertThat(operative.getModified()).isEqualTo(NOW);
        assertThat(operative.getDeleted()).isNull();
        assertThat(operative.getCosm()).isEqualTo(Operative.CORE_EARTH);
        assertThat(operative.getXp()).isZero();
        assertThat(operative.getMoney()).isZero();
        assertThat(operative.getHistory()).isEmpty();
        assertThat(operative.getClearance()).isEqualTo(ClearanceLevel.ALPHA);
        assertThat(operative.isRetired()).isFalse();
    }

    @Test
    void coreEarthReferencesTheCodexCatalogEntry() {
        assertThat(Operative.CORE_EARTH)
                .isEqualTo(new CosmReference(UUID.fromString("f56ffdc1-8637-4ebb-835f-4a39e24f21da"), "Core Earth"));
    }

    @Test
    void clearanceFollowsTheXp() {
        assertThat(Operative.builder().xp(499).build().getClearance()).isEqualTo(ClearanceLevel.GAMMA);
        assertThat(Operative.builder().xp(1000).build().getClearance()).isEqualTo(ClearanceLevel.OMEGA);
    }

    @Test
    void historyIsAnUnmodifiableCopy() {
        List<OperativeHistoryEntry> entries = new ArrayList<>(List.of(mission("first", NOW.minusDays(2))));
        Operative operative = Operative.builder().history(entries).build();
        entries.add(mission("second", NOW));

        assertThat(operative.getHistory()).hasSize(1);
        assertThatThrownBy(() -> operative.getHistory().add(mission("third", NOW)))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void emptyHistoryHasNoLastMissionDate() {
        Operative operative = Operative.builder().build();

        assertThat(operative.getNoOfMissions()).isZero();
        assertThat(operative.lastMissionDate()).isEmpty();
    }

    @Test
    void singleHistoryEntriesCanBeAdded() {
        Operative operative = Operative.builder().historyEntry(mission("first", NOW)).build();

        assertThat(operative.getNoOfMissions()).isEqualTo(1);
    }

    @Test
    void countsMissionsAndReportsTheLastMissionDate() {
        Operative operative = Operative.builder()
                .history(List.of(mission("first", NOW.minusDays(2)), mission("second", NOW)))
                .build();

        assertThat(operative.getNoOfMissions()).isEqualTo(2);
        assertThat(operative.lastMissionDate()).contains(NOW);
    }

    @Test
    void lastMissionWithoutDateHasNoLastMissionDate() {
        Operative operative = Operative.builder().history(List.of(mission("undated", null))).build();

        assertThat(operative.lastMissionDate()).isEmpty();
    }

    @Test
    void retiringReturnsARetiredCopy() {
        Operative active = Operative.newFor("klenkes74", Clock.offset(CLOCK, java.time.Duration.ofDays(-1)));

        Operative retired = active.retire(CLOCK);

        assertThat(retired.isRetired()).isTrue();
        assertThat(retired.getDeleted()).isEqualTo(NOW);
        assertThat(retired.getModified()).isEqualTo(NOW);
        assertThat(retired).isEqualTo(active);
        assertThat(active.isRetired()).isFalse();
    }

    @Test
    void equalityIsBasedOnTheId() {
        UUID id = UUID.randomUUID();

        assertThat(Operative.builder().id(id).name("Alpha").build())
                .isEqualTo(Operative.builder().id(id).name("Beta").build())
                .hasSameHashCodeAs(Operative.builder().id(id).build())
                .isNotEqualTo(Operative.builder().id(UUID.randomUUID()).name("Alpha").build());
        assertThat(Operative.builder().id(id).name("Alpha").notes("secret").build().toString())
                .contains("Alpha")
                .doesNotContain("secret");
    }

    private static OperativeHistoryEntry mission(final String name, final OffsetDateTime date) {
        return OperativeHistoryEntry.builder().missionName(name).missionDate(date).build();
    }
}
