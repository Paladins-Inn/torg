/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The debriefs and the teams in the copies of Core Earth News (ADR-065): a debrief takes its factions and time from its
 * briefing and its name from the mission, a team keeps the operatives with a consent only, and the first value of these
 * fields changes no text of an editor.
 */
class DebriefSourceTest {
    private static final Instant GAME = Instant.parse("2026-12-20T18:00:00Z");
    private static final UUID MISSION_ID = new UUID(0, 0xa1);
    private static final UUID BRIEFING_ID = new UUID(0, 0xb1);
    private static final UUID HERO = new UUID(0, 0xc1);
    private static final UUID OTHER = new UUID(0, 0xc2);
    private static final SourceObject MISSION = SourceObject.builder().ref(new SourceRef(SourceKind.MISSION, MISSION_ID))
            .version(1).name("SYN Mission").factions(Set.of("syn-alpha", "syn-beta")).build();
    private static final SourceObject BRIEFING = SourceObject.builder()
            .ref(new SourceRef(SourceKind.BRIEFING, BRIEFING_ID)).version(2).parentId(MISSION_ID)
            .factions(Set.of("syn-alpha")).happened(GAME).build();

    private static SourceObject debrief() {
        return SourceObject.builder().ref(new SourceRef(SourceKind.DEBRIEF, new UUID(0, 0xd1))).version(1)
                .parentId(BRIEFING_ID).summary("SYN debrief").outcome("GOOD").ced(LocalDate.of(2018, 4, 1))
                .team(List.of(new TeamMember(OTHER, "SYN other", "SUCCESS"), new TeamMember(HERO, "SYN hero", "GOOD")))
                .build();
    }

    @Test
    void theKindsKnowTheirParentsAndTeams() {
        assertThat(SourceKind.DEBRIEF.area()).isEqualTo("debrief");
        assertThat(SourceKind.DEBRIEF.parent()).isEqualTo(SourceKind.BRIEFING);
        assertThat(SourceKind.BRIEFING.parent()).isEqualTo(SourceKind.MISSION);
        assertThat(SourceKind.MISSION.parent()).isNull();
        assertThat(SourceKind.values()).filteredOn(SourceKind::hasTeam)
                .containsExactly(SourceKind.REPORT, SourceKind.DEBRIEF);
        assertThat(SourceKind.DEBRIEF.isTickerKind()).isFalse();
        assertThat(SourceKind.DEBRIEF.isCampaignWide()).isFalse();
    }

    @Test
    void aDebriefTakesItsFactionsAndTimeFromTheBriefingAndItsNameFromTheMission() {
        SourceObject joined = debrief().joined(BRIEFING, MISSION);

        assertThat(joined.factions()).containsExactly("syn-alpha");
        assertThat(joined.happened()).isEqualTo(GAME);
        assertThat(joined.name()).isEqualTo("SYN Mission");
        assertThat(joined.summary()).isEqualTo("SYN debrief");
        assertThat(debrief().joined(BRIEFING, null).name()).isNull();
        assertThat(debrief().joined(null, null).factions()).isEmpty();
        assertThat(debrief().joined(null, null).happened()).isNull();
        assertThat(MISSION.joined(BRIEFING, MISSION)).as("other kinds stay").isSameAs(MISSION);
    }

    @Test
    void theTeamIsSortedAndKeepsTheConsentingOperativesOnly() {
        assertThat(debrief().team()).extracting(TeamMember::operative).containsExactly(HERO, OTHER);
        assertThat(debrief().keepingTeam(Set.of(HERO)).team()).containsExactly(new TeamMember(HERO, "SYN hero", "GOOD"));
        assertThat(debrief().keepingTeam(Set.of()).team()).isEmpty();
        assertThat(MISSION.team()).isEmpty();
        List<TeamMember> mutable = new ArrayList<>(List.of(new TeamMember(HERO, null, null)));
        SourceObject copy = MISSION.toBuilder().team(mutable).build();
        mutable.clear();
        assertThat(copy.team()).hasSize(1);
        assertThat(new TeamMember(HERO, null, null).ref()).isEqualTo(new SourceRef(SourceKind.OPERATIVE, HERO));
        assertThatThrownBy(() -> new TeamMember(null, "x", "y")).isInstanceOf(NullPointerException.class);
    }

    @Test
    void theParentAndTheTeamChangeTheFingerprintOnlyWithAValue() {
        SourceObject plain = MISSION.toBuilder().build();

        assertThat(plain.fingerprint()).isEqualTo(ConsentDeclarationTest.formerFingerprint(plain));
        assertThat(BRIEFING.fingerprint()).isNotEqualTo(BRIEFING.toBuilder().parentId(null).build().fingerprint());
        assertThat(debrief().fingerprint())
                .isNotEqualTo(debrief().keepingTeam(Set.of(HERO)).fingerprint())
                .isNotEqualTo(debrief().toBuilder().team(List.of(new TeamMember(HERO, "SYN changed", "GOOD"),
                        new TeamMember(OTHER, "SYN other", "SUCCESS"))).build().fingerprint())
                .isNotEqualTo(debrief().toBuilder().team(List.of(new TeamMember(HERO, "SYN hero", "FAILED"),
                        new TeamMember(OTHER, "SYN other", "SUCCESS"))).build().fingerprint());
    }

    @Test
    void theFirstParentTeamAndJoinAddDataOnly() {
        SourceObject unjoined = debrief().toBuilder().team(List.of()).build();
        SourceObject joined = debrief().joined(BRIEFING, MISSION).toBuilder().version(2).build();
        SourceObject briefingBefore = BRIEFING.toBuilder().parentId(null).version(1).build();

        assertThat(joined.onlyAddsData(unjoined)).as("join and team").isTrue();
        assertThat(BRIEFING.onlyAddsData(briefingBefore)).as("the first parent").isTrue();
        assertThat(debrief().joined(BRIEFING, null).onlyAddsData(unjoined.joined(BRIEFING, null)))
                .as("the first team").isTrue();
        assertThat(debrief().joined(BRIEFING, MISSION).onlyAddsData(debrief().joined(BRIEFING, null)))
                .as("the first name of the mission").isTrue();
        assertThat(debrief().joined(BRIEFING, MISSION.toBuilder().name("SYN Renamed").build())
                .onlyAddsData(debrief().joined(BRIEFING, MISSION))).as("a new name").isFalse();
        assertThat(debrief().keepingTeam(Set.of(HERO)).onlyAddsData(debrief())).as("a smaller team").isFalse();
        assertThat(BRIEFING.toBuilder().parentId(new UUID(0, 0xa2)).build().onlyAddsData(BRIEFING))
                .as("another parent").isFalse();
        SourceObject otherKind = SourceObject.builder().ref(new SourceRef(SourceKind.REPORT, new UUID(0, 0xe1)))
                .version(1).build();
        assertThat(otherKind.toBuilder().name("SYN Report").factions(Set.of("syn-alpha")).build()
                .onlyAddsData(otherKind)).as("only a debrief is joined").isFalse();
    }
}
