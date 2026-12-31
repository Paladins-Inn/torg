/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.data;

import de.paladinsinn.torg.cen.application.port.out.SourcePersistencePort;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceObject;
import de.paladinsinn.torg.cen.domain.SourceRecord;
import de.paladinsinn.torg.cen.domain.SourceRef;
import de.paladinsinn.torg.cen.domain.TeamMember;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The parents, the teams, and the version of the declaration of the source copies against PostgreSQL (ADR-065): they
 * round-trip, an operative leaves every team, and the retention keeps a parent while a copy names it. The data is
 * generated in the test.
 */
@SpringBootTest(classes = {CenDataTestApplication.class, CenPersistenceIT.Containers.class})
@ActiveProfiles("test")
class DebriefPersistenceIT {
    private static final Instant NOW = Instant.parse("2026-12-31T12:00:00Z");
    private static final UUID HERO = UUID.randomUUID();
    private static final UUID OTHER = UUID.randomUUID();

    @Autowired
    private SourcePersistencePort sources;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void cleanUp() {
        jdbc.update("DELETE FROM cen_article");
        jdbc.update("DELETE FROM cen_source");
    }

    private static SourceObject debrief(final UUID briefing) {
        return SourceObject.builder().ref(new SourceRef(SourceKind.DEBRIEF, UUID.randomUUID())).version(2)
                .parentId(briefing).name("SYN Mission").summary("SYN debrief").outcome("GOOD")
                .factions(Set.of("synthetic")).happened(NOW)
                .team(List.of(new TeamMember(HERO, "SYN hero", "GOOD"), new TeamMember(OTHER, null, null))).build();
    }

    @Test
    void theParentTheTeamAndTheDeclarationRoundTrip() {
        UUID briefing = UUID.randomUUID();
        SourceObject debrief = debrief(briefing);
        SourceObject operative = SourceObject.builder().ref(new SourceRef(SourceKind.OPERATIVE, HERO)).version(1)
                .name("SYN Hero").newsConsent(true).newsConsentDeclaration("2026-12-31").build();
        sources.save(new SourceRecord(debrief, NOW));
        sources.save(new SourceRecord(operative, NOW));

        assertThat(sources.find(debrief.ref()).orElseThrow().source()).isEqualTo(debrief);
        assertThat(sources.find(operative.ref()).orElseThrow().source().coversAiProcessing()).isTrue();
        assertThat(sources.findByParent(briefing)).extracting(SourceRecord::source).containsExactly(debrief);
        assertThat(sources.findByParent(UUID.randomUUID())).isEmpty();

        SourceObject smaller = debrief.keepingTeam(Set.of(OTHER)).toBuilder().version(3).build();
        sources.save(new SourceRecord(smaller, NOW));
        assertThat(sources.find(debrief.ref()).orElseThrow().source().team()).extracting(TeamMember::operative)
                .containsExactly(OTHER);
    }

    @Test
    void anOperativeLeavesEveryTeam() {
        SourceObject first = debrief(UUID.randomUUID());
        SourceObject second = debrief(UUID.randomUUID());
        sources.save(new SourceRecord(first, NOW));
        sources.save(new SourceRecord(second, NOW));

        sources.forgetTeamMember(HERO);

        assertThat(sources.findAll(List.of(first.ref(), second.ref()))).allSatisfy(debrief ->
                assertThat(debrief.team()).extracting(TeamMember::operative).containsExactly(OTHER));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM cen_source_team WHERE operative_id = ?", Integer.class,
                HERO)).isZero();
    }

    @Test
    void theRetentionKeepsAParentWhileACopyNamesIt() {
        Instant old = NOW.minus(100, ChronoUnit.DAYS);
        SourceObject mission = SourceObject.builder().ref(new SourceRef(SourceKind.MISSION, UUID.randomUUID()))
                .version(1).name("SYN Mission").build();
        SourceObject briefing = SourceObject.builder().ref(new SourceRef(SourceKind.BRIEFING, UUID.randomUUID()))
                .version(1).parentId(mission.ref().id()).build();
        SourceObject debrief = debrief(briefing.ref().id());
        sources.save(new SourceRecord(mission, old));
        sources.save(new SourceRecord(briefing, old));
        sources.save(new SourceRecord(debrief, old));

        assertThat(sources.deleteWithoutArticlesReceivedBefore(NOW.minus(90, ChronoUnit.DAYS))).isOne();
        assertThat(sources.find(debrief.ref())).isEmpty();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM cen_source_team", Integer.class)).isZero();
        assertThat(sources.deleteWithoutArticlesReceivedBefore(NOW.minus(90, ChronoUnit.DAYS))).isOne();
        assertThat(sources.find(briefing.ref())).isEmpty();
        assertThat(sources.deleteWithoutArticlesReceivedBefore(NOW.minus(90, ChronoUnit.DAYS))).isOne();
        assertThat(sources.find(mission.ref())).isEmpty();
    }
}
