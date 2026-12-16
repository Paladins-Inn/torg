/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.liquibase;

import de.paladinsinn.torg.codex.domain.model.ClearanceLevel;
import de.paladinsinn.torg.codex.domain.model.SuccessState;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.OperativeFilter;
import de.paladinsinn.torg.dcis.data.DcisDataTestApplication;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaOperativePersistenceAdapter;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeHistoryEntry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Applies the DCIS Liquibase changelog to PostgreSQL, validates the JPA mapping against it
 * ({@code ddl-auto=validate}) and round-trips operatives through the persistence adapter.
 */
@Testcontainers
@SpringBootTest(classes = DcisDataTestApplication.class)
@ActiveProfiles("test")
class DcisPersistenceIT {
    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:19-alpine")
            .withInitScript("dcis-schema.sql");

    private static final Clock CLOCK = Clock.systemUTC();

    @Autowired
    private JpaOperativePersistenceAdapter adapter;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void cleanUp() {
        jdbc.update("DELETE FROM dcis_operative");
    }

    @Test
    void liquibaseCreatedTheBaselineSchema() {
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM databasechangelog WHERE author = 'codex' AND id IN ("
                        + "'2026-12-12-001-expand', '2026-12-14-001-expand', '2026-12-14-002-migrate',"
                        + " '2026-12-14-003-contract')",
                Integer.class)).isEqualTo(4);
        assertThat(jdbc.queryForList(
                "SELECT column_name FROM information_schema.columns WHERE table_schema = 'dcis' AND table_name = 'dcis_operative'",
                String.class))
                .contains("faction_slug", "cosm_slug", "occupation", "portrait_url")
                .doesNotContain("cosm_id", "cosm_name");
        assertThat(jdbc.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = 'dcis' AND table_name LIKE 'dcis_operative%'",
                String.class)).containsExactlyInAnyOrder("dcis_operative", "dcis_operative_history");
    }

    @Test
    void allTablesLiveInTheSchemaDcisNoneInPublic() {
        assertThat(jdbc.queryForObject("SELECT current_schema()", String.class)).isEqualTo("dcis");
        assertThat(jdbc.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = 'dcis'", String.class))
                .contains("dcis_operative", "dcis_operative_history", "databasechangelog", "databasechangeloglock");
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM information_schema.tables WHERE table_schema = 'public'", Integer.class))
                .as("no table of DCIS or of Liquibase in the schema public")
                .isZero();
    }

    @Test
    void everyChangesetCarriesTheVersionLabelOfTheModule() {
        assertThat(jdbc.queryForList(
                "SELECT labels FROM databasechangelog WHERE id <> 'dcis-data-version' ORDER BY orderexecuted",
                String.class))
                .isNotEmpty()
                .allMatch(label -> label.matches("(dcis-data-schema|torg-images)-\\d+\\.\\d+\\.\\d+"));
        assertThat(jdbc.queryForObject(
                "SELECT labels FROM databasechangelog WHERE id = '2026-12-12-001-expand'", String.class))
                .isEqualTo("dcis-data-schema-2.0.0");
    }

    @Test
    void theDatabaseIsTaggedWithTheVersionOfDcisData() {
        assertThat(jdbc.queryForList("SELECT tag FROM databasechangelog WHERE tag IS NOT NULL", String.class))
                .singleElement()
                .asString()
                .matches("dcis-data-schema-\\d+\\.\\d+\\.\\d+(-SNAPSHOT)?");
        assertThat(jdbc.queryForObject(
                "SELECT author FROM databasechangelog WHERE id = 'dcis-data-version'", String.class))
                .isEqualTo("codex");
    }

    @Test
    void roundTripsOperativesWithTheirPersonnelFile() {
        OffsetDateTime mission = OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
        Operative operative = Operative.newFor("tester42", CLOCK).toBuilder()
                .name("Quin-Sebastian")
                .xp(60)
                .historyEntry(OperativeHistoryEntry.builder()
                        .missionName("Relics of Power")
                        .missionDate(mission)
                        .success(SuccessState.OUTSTANDING)
                        .report("Saved the day.")
                        .build())
                .build();

        Operative saved = adapter.save(operative);
        Operative loaded = adapter.findById(saved.getId()).orElseThrow();

        assertThat(loaded.getName()).isEqualTo("Quin-Sebastian");
        assertThat(loaded.getCosm()).isEqualTo(Operative.CORE_EARTH);
        assertThat(loaded.getNoOfMissions()).isEqualTo(1);
        assertThat(loaded.getHistory().getFirst().getCreated()).isNotNull();
        assertThat(loaded.getHistory().getFirst().getSuccess()).isEqualTo(SuccessState.OUTSTANDING);
        assertThat(loaded.lastMissionDate()).hasValueSatisfying(date -> assertThat(date).isEqualTo(mission));
    }

    @Test
    void roundTripsFactionOccupationAndPortrait() {
        Operative saved = adapter.save(Operative.newFor("other-faction", "tester42", CLOCK).toBuilder()
                .name("Quin").cosm("aysle").occupation("Pilot").portraitUrl("https://example.org/a.png").build());

        Operative loaded = adapter.findById(saved.getId()).orElseThrow();

        assertThat(loaded.getFaction()).isEqualTo("other-faction");
        assertThat(loaded.getCosm()).isEqualTo("aysle");
        assertThat(loaded.getOccupation()).isEqualTo("Pilot");
        assertThat(loaded.getPortraitUrl()).isEqualTo("https://example.org/a.png");
    }

    @Test
    void searchIsScopedToTheFactionAndFiltersByTextCosmClearanceAndRetirement() {
        adapter.save(operative("delphi-council", "Quin-Sebastian", "core-earth", 0));
        adapter.save(operative("delphi-council", "Quincy", "aysle", 60));
        adapter.save(operative("delphi-council", "Gamma-Knight", "aysle", 250));
        adapter.save(operative("delphi-council", "Delta-Knight", "aysle", 600));
        adapter.save(operative("delphi-council", "Omega-Knight", "aysle", 1000));
        adapter.save(operative("delphi-council", "Retired-Quin", "aysle", 0).retire(CLOCK));
        adapter.save(operative("other-faction", "Quin-Other", "aysle", 0));
        adapter.save(operative("delphi-council", "Per_cent%Sign", "aysle", 0));

        PageRequest all = new PageRequest(0, 50);

        assertThat(names(adapter.search("delphi-council", OperativeFilter.all(), all)))
                .containsExactlyInAnyOrder("Delta-Knight", "Gamma-Knight", "Omega-Knight", "Per_cent%Sign", "Quin-Sebastian",
                        "Quincy");
        assertThat(names(adapter.search("other-faction", OperativeFilter.all(), all))).containsExactly("Quin-Other");
        assertThat(names(adapter.search("delphi-council", new OperativeFilter("  QUIN ", null, null, false), all)))
                .containsExactlyInAnyOrder("Quin-Sebastian", "Quincy");
        assertThat(names(adapter.search("delphi-council", new OperativeFilter("quin", null, null, true), all)))
                .containsExactlyInAnyOrder("Quin-Sebastian", "Quincy", "Retired-Quin");
        assertThat(names(adapter.search("delphi-council", new OperativeFilter("r_c", null, null, false), all)))
                .containsExactly("Per_cent%Sign");
        assertThat(names(adapter.search("delphi-council", new OperativeFilter("%", null, null, false), all)))
                .containsExactly("Per_cent%Sign");
        assertThat(names(adapter.search("delphi-council", new OperativeFilter("t\\", null, null, false), all)))
                .isEmpty();
        assertThat(names(adapter.search("delphi-council", new OperativeFilter(" ", "core-earth", null, false), all)))
                .containsExactly("Quin-Sebastian");
        assertThat(names(adapter.search("delphi-council", new OperativeFilter(null, " ", null, false), all)))
                .hasSize(6);
        assertThat(names(adapter.search("delphi-council",
                new OperativeFilter(null, null, ClearanceLevel.ALPHA, false), all)))
                .containsExactlyInAnyOrder("Per_cent%Sign", "Quin-Sebastian");
        assertThat(names(adapter.search("delphi-council",
                new OperativeFilter(null, null, ClearanceLevel.BETA, false), all))).containsExactly("Quincy");
        assertThat(names(adapter.search("delphi-council",
                new OperativeFilter(null, null, ClearanceLevel.GAMMA, false), all))).containsExactly("Gamma-Knight");
        assertThat(names(adapter.search("delphi-council",
                new OperativeFilter(null, null, ClearanceLevel.DELTA, false), all))).containsExactly("Delta-Knight");
        assertThat(names(adapter.search("delphi-council",
                new OperativeFilter(null, null, ClearanceLevel.OMEGA, false), all))).containsExactly("Omega-Knight");
        assertThat(adapter.search("delphi-council", OperativeFilter.all(), new PageRequest(1, 4)).content())
                .hasSize(2);
    }

    @Test
    void updatesAndRetiresExistingOperatives() {
        Operative saved = adapter.save(Operative.newFor("tester42", CLOCK).toBuilder().name("Quin").build());

        adapter.save(saved.toBuilder().name("Quin-Renamed").build());
        Operative retired = adapter.save(adapter.findById(saved.getId()).orElseThrow().retire(CLOCK));

        assertThat(retired.getName()).isEqualTo("Quin-Renamed");
        assertThat(adapter.findById(saved.getId())).hasValueSatisfying(op -> assertThat(op.isRetired()).isTrue());
    }

    @Test
    void listsAndPagesOperativesOfANamespace() {
        for (String name : new String[] {"Alpha", "Bravo", "Charlie"}) {
            adapter.save(Operative.newFor("tester42", CLOCK).toBuilder().name(name).build());
        }
        adapter.save(Operative.newFor("someone-else", CLOCK).toBuilder().name("Delta").build());

        Page<Operative> page = adapter.findByNameSpace("tester42", new PageRequest(1, 2));

        assertThat(adapter.findByNameSpace("tester42")).hasSize(3);
        assertThat(page.content()).hasSize(1);
        assertThat(page.totalElements()).isEqualTo(3);
        assertThat(page.totalPages()).isEqualTo(2);
        assertThat(adapter.findAll(new PageRequest(0, 10)).totalElements()).isEqualTo(4);
    }

    @Test
    void deletingRemovesThePersonnelFile() {
        Operative saved = adapter.save(Operative.newFor("tester42", CLOCK).toBuilder()
                .name("Quin")
                .historyEntry(OperativeHistoryEntry.builder()
                        .missionName("Relics of Power")
                        .missionDate(OffsetDateTime.now(CLOCK))
                        .build())
                .build());

        adapter.deleteById(saved.getId());

        assertThat(adapter.findById(saved.getId())).isEmpty();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM dcis_operative_history", Integer.class)).isZero();
    }

    @Test
    void namesAreUniqueWithinANamespace() {
        adapter.save(Operative.newFor("tester42", CLOCK).toBuilder().name("Quin").build());
        Operative duplicate = Operative.newFor("tester42", CLOCK).toBuilder().name("Quin").build();

        assertThatThrownBy(() -> adapter.save(duplicate)).isInstanceOf(DataIntegrityViolationException.class);
    }

    private static Operative operative(final String faction, final String name, final String cosm, final long xp) {
        return Operative.newFor(faction, "tester42", CLOCK).toBuilder().name(name).cosm(cosm).xp(xp).build();
    }

    private static List<String> names(final Page<Operative> page) {
        return page.content().stream().map(Operative::getName).toList();
    }

    @Test
    void unknownIdsAreNotFound() {
        assertThat(adapter.findById(UUID.randomUUID())).isEmpty();
    }
}
