/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.liquibase;

import de.paladinsinn.torg.codex.domain.model.SuccessState;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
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
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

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
                "SELECT count(*) FROM databasechangelog WHERE id = '2026-12-12-001-expand' AND author = 'codex'",
                Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_name LIKE 'dcis_operative%'",
                String.class)).containsExactlyInAnyOrder("dcis_operative", "dcis_operative_history");
    }

    @Test
    void roundTripsOperativesWithTheirPersonnelFile() {
        OffsetDateTime mission = OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
        Operative operative = Operative.newFor("klenkes74", CLOCK).toBuilder()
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
    void updatesAndRetiresExistingOperatives() {
        Operative saved = adapter.save(Operative.newFor("klenkes74", CLOCK).toBuilder().name("Quin").build());

        adapter.save(saved.toBuilder().name("Quin-Renamed").build());
        Operative retired = adapter.save(adapter.findById(saved.getId()).orElseThrow().retire(CLOCK));

        assertThat(retired.getName()).isEqualTo("Quin-Renamed");
        assertThat(adapter.findById(saved.getId())).hasValueSatisfying(op -> assertThat(op.isRetired()).isTrue());
    }

    @Test
    void listsAndPagesOperativesOfANamespace() {
        for (String name : new String[] {"Alpha", "Bravo", "Charlie"}) {
            adapter.save(Operative.newFor("klenkes74", CLOCK).toBuilder().name(name).build());
        }
        adapter.save(Operative.newFor("someone-else", CLOCK).toBuilder().name("Delta").build());

        Page<Operative> page = adapter.findByNameSpace("klenkes74", new PageRequest(1, 2));

        assertThat(adapter.findByNameSpace("klenkes74")).hasSize(3);
        assertThat(page.content()).hasSize(1);
        assertThat(page.totalElements()).isEqualTo(3);
        assertThat(page.totalPages()).isEqualTo(2);
        assertThat(adapter.findAll(new PageRequest(0, 10)).totalElements()).isEqualTo(4);
    }

    @Test
    void deletingRemovesThePersonnelFile() {
        Operative saved = adapter.save(Operative.newFor("klenkes74", CLOCK).toBuilder()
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
        adapter.save(Operative.newFor("klenkes74", CLOCK).toBuilder().name("Quin").build());
        Operative duplicate = Operative.newFor("klenkes74", CLOCK).toBuilder().name("Quin").build();

        assertThatThrownBy(() -> adapter.save(duplicate)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void unknownIdsAreNotFound() {
        assertThat(adapter.findById(UUID.randomUUID())).isEmpty();
    }
}
