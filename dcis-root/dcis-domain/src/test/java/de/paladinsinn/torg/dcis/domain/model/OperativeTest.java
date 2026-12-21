/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;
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
        Operative operative = Operative.newFor("tester42", CLOCK);

        assertThat(operative.getId()).isNotNull();
        assertThat(operative.getNameSpace()).isEqualTo("tester42");
        assertThat(operative.getCreated()).isEqualTo(NOW);
        assertThat(operative.getModified()).isEqualTo(NOW);
        assertThat(operative.getDeleted()).isNull();
        assertThat(operative.getCosm()).isEqualTo(Operative.CORE_EARTH);
        assertThat(operative.getFaction()).isEqualTo(Operative.DEFAULT_FACTION);
        assertThat(operative.getOccupation()).isNull();
        assertThat(operative.getPortraitUrl()).isNull();
        assertThat(operative.getXp()).isZero();
        assertThat(operative.getMoney()).isZero();
        assertThat(operative.getHistory()).isEmpty();
        assertThat(operative.getClearance()).isEqualTo(ClearanceLevel.ALPHA);
        assertThat(operative.isRetired()).isFalse();
    }

    @Test
    void defaultsAreSlugs() {
        assertThat(Operative.CORE_EARTH).isEqualTo("core-earth");
        assertThat(Operative.DEFAULT_FACTION).isEqualTo("delphi-council");
    }

    @Test
    void newOperativeBelongsToTheGivenFaction() {
        Operative operative = Operative.newFor("other-faction", "tester42", CLOCK);

        assertThat(operative.getFaction()).isEqualTo("other-faction");
        assertThat(operative.getNameSpace()).isEqualTo("tester42");
    }

    @Test
    void pseudonymizingRemovesPersonalDataAndRetires() {
        UUID id = UUID.randomUUID();
        Operative original = Operative.builder()
                .id(id).faction("other-faction").nameSpace("tester42").name("Quin")
                .cosm("aysle").occupation("Pilot").portraitUrl("/images/" + UUID.randomUUID())
                .description("Secret").notes("internal").xp(120).money(400)
                .historyEntry(mission("first", NOW))
                .modified(NOW.minusDays(3))
                .build();

        Operative pseudonym = original.pseudonymize(CLOCK);

        assertThat(pseudonym.getNameSpace()).isEqualTo(Operative.PSEUDONYM_NAMESPACE).isEqualTo("torganized-play");
        assertThat(pseudonym.getName()).isEqualTo("pseudonym-" + id.toString().replace("-", ""));
        assertThat(new OperativeNamingPolicy().violationsOf(pseudonym)).isEmpty();
        assertThat(pseudonym.getDescription()).isNull();
        assertThat(pseudonym.getPortraitUrl()).isNull();
        assertThat(pseudonym.getDeleted()).isEqualTo(NOW);
        assertThat(pseudonym.getModified()).isEqualTo(NOW);
        assertThat(pseudonym.getFaction()).isEqualTo("other-faction");
        assertThat(pseudonym.getCosm()).isEqualTo("aysle");
        assertThat(pseudonym.getOccupation()).isEqualTo("Pilot");
        assertThat(pseudonym.getNotes()).isEqualTo("internal");
        assertThat(pseudonym.getXp()).isEqualTo(120);
        assertThat(pseudonym.getMoney()).isEqualTo(400);
        assertThat(pseudonym.getHistory()).hasSize(1);
    }

    @Test
    void pseudonymizingKeepsAnExistingRetirementTime() {
        OffsetDateTime earlier = NOW.minusDays(5);
        Operative retired = Operative.builder().id(UUID.randomUUID()).deleted(earlier).build();

        assertThat(retired.pseudonymize(CLOCK).getDeleted()).isEqualTo(earlier);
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
        Operative active = Operative.newFor("tester42", Clock.offset(CLOCK, java.time.Duration.ofDays(-1)));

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

    // ---- reports of the personnel file, mirroring the missions ----

    @Test
    void newOperativesHaveNoReports() {
        Operative operative = Operative.newFor("tester42", CLOCK);

        assertThat(operative.getReports()).isEmpty();
        assertThat(operative.getNoOfReports()).isZero();
        assertThat(operative.lastReportDate()).isEmpty();
    }

    @Test
    void reportsAreAnUnmodifiableCopyAndKeptByThePseudonymization() {
        List<OperativeReportEntry> entries = new ArrayList<>(List.of(report("first", NOW.minusDays(2))));
        Operative operative = Operative.builder().id(UUID.randomUUID()).reports(entries).build();
        entries.add(report("second", NOW));

        assertThat(operative.getReports()).hasSize(1);
        assertThatThrownBy(() -> operative.getReports().add(report("third", NOW)))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThat(operative.pseudonymize(CLOCK).getReports()).hasSize(1);
    }

    @Test
    void countsReportsAndReportsTheLastReportDate() {
        Operative single = Operative.builder().reportEntry(report("first", NOW)).build();
        Operative operative = Operative.builder()
                .reports(List.of(report("first", NOW.minusDays(2)), report("second", NOW)))
                .build();

        assertThat(single.getNoOfReports()).isEqualTo(1);
        assertThat(operative.getNoOfReports()).isEqualTo(2);
        assertThat(operative.lastReportDate()).contains(NOW);
        assertThat(Operative.builder().reports(List.of(report("undated", null))).build().lastReportDate()).isEmpty();
    }

    private static OperativeReportEntry report(final String name, final OffsetDateTime date) {
        return OperativeReportEntry.builder().reportName(name).reportDate(date).build();
    }

    private static OperativeHistoryEntry mission(final String name, final OffsetDateTime date) {
        return OperativeHistoryEntry.builder().missionName(name).missionDate(date).build();
    }
}
