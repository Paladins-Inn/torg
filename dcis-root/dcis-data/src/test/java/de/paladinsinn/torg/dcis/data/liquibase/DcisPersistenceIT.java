/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.liquibase;

import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;
import de.paladinsinn.torg.core.domain.rules.SuccessState;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.OperativeFilter;
import de.paladinsinn.torg.dcis.data.DcisDataTestApplication;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPseudonymization;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaFactionPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaHistoryPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaOperativePersistenceAdapter;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeHistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.OperativeReportEntry;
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
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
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

    @Autowired
    private JpaHistoryPersistenceAdapter history;

    @Autowired
    private JpaFactionPersistenceAdapter factions;

    @BeforeEach
    void cleanUp() {
        jdbc.update("DELETE FROM dcis_faction");
        jdbc.update("DELETE FROM dcis_operative");
        jdbc.update("DELETE FROM history_entry");
    }

    @Test
    void liquibaseCreatedTheBaselineSchema() {
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM databasechangelog WHERE author = 'paladins-inn' AND id = '2026-12-17-001-baseline'",
                Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForList(
                "SELECT column_name FROM information_schema.columns WHERE table_schema = 'dcis' AND table_name = 'dcis_operative'",
                String.class))
                .contains("faction_slug", "cosm_slug", "occupation", "portrait_url")
                .doesNotContain("cosm_id", "cosm_name");
        assertThat(jdbc.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = 'dcis' AND table_name LIKE 'dcis_operative%'",
                String.class)).containsExactlyInAnyOrder("dcis_operative", "dcis_operative_history",
                "dcis_operative_report");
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
                "SELECT labels FROM databasechangelog WHERE id = '2026-12-17-001-baseline'", String.class))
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
                .isEqualTo("paladins-inn");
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
    void roundTripsOperativesWithTheirReportsAndDeletesThemWithTheOperative() {
        OffsetDateTime date = OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
        Operative saved = adapter.save(Operative.newFor("tester42", CLOCK).toBuilder()
                .name("Quin-Reported")
                .historyEntry(OperativeHistoryEntry.builder().missionName("Synthetic Mission").missionDate(date)
                        .build())
                .reportEntry(OperativeReportEntry.builder()
                        .reportName("Synthetic Report")
                        .reportDate(date)
                        .success(SuccessState.GOOD)
                        .report("Synthetic report text")
                        .build())
                .build());

        Operative loaded = adapter.findById(saved.getId()).orElseThrow();

        assertThat(loaded.getNoOfMissions()).isEqualTo(1);
        assertThat(loaded.getNoOfReports()).isEqualTo(1);
        assertThat(loaded.getReports().getFirst().getCreated()).isNotNull();
        assertThat(loaded.getReports().getFirst().getSuccess()).isEqualTo(SuccessState.GOOD);
        assertThat(loaded.getReports().getFirst().getReport()).isEqualTo("Synthetic report text");
        assertThat(loaded.lastReportDate()).contains(date);

        adapter.deleteById(saved.getId());

        assertThat(jdbc.queryForObject("SELECT count(*) FROM dcis_operative_report", Integer.class)).isZero();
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

    // ---- history of the data objects (ADR-053) ----

    private HistoryEntry entry(final UUID owner, final String creator, final HistoryType type, final String data,
                               final OffsetDateTime created) {
        return HistoryEntry.builder().ownerType(HistoryOwnerType.OPERATIVE).ownerId(owner).creator(creator)
                .type(type).data(data).created(created).build();
    }

    private List<String> texts(final UUID owner, final Set<HistoryType> types, final String privateCreator,
                               final boolean includeDeleted) {
        return history.find(HistoryOwnerType.OPERATIVE, owner, types, privateCreator, includeDeleted,
                new PageRequest(0, 50)).content().stream().map(HistoryEntry::getData).toList();
    }

    @Test
    void theOperativeAndTheEntryOfItsChangeAreStoredTogether() {
        Operative operative = Operative.newFor("tester42", CLOCK).toBuilder().name("Quin-History").build();
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);

        adapter.save(operative, entry(operative.getId(), "tester42", HistoryType.PUBLIC, "Created operative", now));

        assertThat(adapter.findById(operative.getId())).isPresent();
        assertThat(texts(operative.getId(), EnumSet.allOf(HistoryType.class), null, false))
                .containsExactly("Created operative");
        assertThat(jdbc.queryForObject("SELECT modified = created FROM history_entry", Boolean.class)).isTrue();

        // an entry that can not be stored rolls the change back
        Operative renamed = adapter.findById(operative.getId()).orElseThrow().toBuilder().name("Quin-Rolled").build();
        assertThatThrownBy(() -> adapter.save(renamed, entry(operative.getId(), null, HistoryType.PUBLIC,
                "Modified operative", now))).isInstanceOf(DataIntegrityViolationException.class);
        assertThat(adapter.findById(operative.getId()).orElseThrow().getName()).isEqualTo("Quin-History");
        assertThat(texts(operative.getId(), EnumSet.allOf(HistoryType.class), null, false)).hasSize(1);
    }

    @Test
    void entriesArePagedNewestFirstByTypeCreatorAndDeletion() {
        Operative operative = adapter.save(Operative.newFor("tester42", CLOCK).toBuilder().name("Quin-Log").build());
        UUID id = operative.getId();
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
        history.append(entry(id, "orga", HistoryType.SECRET, "secret", now.minusMinutes(4)));
        history.append(entry(id, "handler", HistoryType.PRIVATE, "private-handler", now.minusMinutes(3)));
        history.append(entry(id, "someone", HistoryType.PRIVATE, "private-other", now.minusMinutes(2)));
        history.append(entry(id, "tester42", HistoryType.PUBLIC, "public", now.minusMinutes(1)));
        history.append(entry(id, "orga", HistoryType.PUBLIC, "deleted", now).toBuilder().deleted(now).build());
        history.append(entry(UUID.randomUUID(), "orga", HistoryType.PUBLIC, "other operative", now));
        history.append(HistoryEntry.builder().ownerType(HistoryOwnerType.MISSION).ownerId(id).creator("orga")
                .data("other kind").created(now).build());

        assertThat(texts(id, EnumSet.allOf(HistoryType.class), null, false))
                .containsExactly("public", "private-other", "private-handler", "secret");
        assertThat(texts(id, EnumSet.allOf(HistoryType.class), null, true))
                .containsExactly("deleted", "public", "private-other", "private-handler", "secret");
        assertThat(texts(id, EnumSet.of(HistoryType.PUBLIC), "handler", false))
                .containsExactly("public", "private-handler");
        assertThat(texts(id, EnumSet.noneOf(HistoryType.class), "handler", false)).containsExactly("private-handler");
        assertThat(texts(id, EnumSet.noneOf(HistoryType.class), null, false)).isEmpty();
        Page<HistoryEntry> second = history.find(HistoryOwnerType.OPERATIVE, id, EnumSet.allOf(HistoryType.class),
                null, false, new PageRequest(1, 3));
        assertThat(second.content()).extracting(HistoryEntry::getData).containsExactly("secret");
        assertThat(second.totalElements()).isEqualTo(4);
        assertThat(second.content().getFirst().getModified()).isEqualTo(now.minusMinutes(4));
    }

    @Test
    void thePseudonymizationRemovesTheFormerOwnerFromTheHistoryAtomically() {
        Operative operative = Operative.newFor("former-owner", CLOCK).toBuilder().name("Quin-Former").build();
        UUID id = operative.getId();
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
        adapter.save(operative, entry(id, "former-owner", HistoryType.PUBLIC, "Created operative", now.minusMinutes(3)));
        history.append(entry(id, "former-owner", HistoryType.PRIVATE, "note of former-owner", now.minusMinutes(2)));
        history.append(entry(id, "judge", HistoryType.SECRET, "ruling of the judge", now.minusMinutes(1)));
        history.append(entry(UUID.randomUUID(), "former-owner", HistoryType.PUBLIC, "other operative", now));
        Operative stored = adapter.findById(id).orElseThrow();
        HistoryPseudonymization rewrite = new HistoryPseudonymization(HistoryOwnerType.OPERATIVE, id, "former-owner",
                Operative.PSEUDONYM_NAMESPACE, HistoryEntry.PSEUDONYMIZED_DATA, now);

        // a failing entry rolls back the rewrite and the pseudonymization
        assertThatThrownBy(() -> adapter.pseudonymize(stored.pseudonymize(CLOCK),
                entry(id, null, HistoryType.PUBLIC, "Deleted operative", now), rewrite))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(adapter.findById(id).orElseThrow().getNameSpace()).isEqualTo("former-owner");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM history_entry WHERE creator = 'former-owner'",
                Integer.class)).isEqualTo(3);

        adapter.pseudonymize(stored.pseudonymize(CLOCK),
                entry(id, Operative.PSEUDONYM_NAMESPACE, HistoryType.PUBLIC, "Deleted operative", now), rewrite);

        assertThat(adapter.findById(id).orElseThrow().getNameSpace()).isEqualTo(Operative.PSEUDONYM_NAMESPACE);
        List<HistoryEntry> entries = history.find(HistoryOwnerType.OPERATIVE, id, EnumSet.allOf(HistoryType.class),
                null, true, new PageRequest(0, 50)).content();
        assertThat(entries).extracting(HistoryEntry::getCreator, HistoryEntry::getData).containsExactly(
                org.assertj.core.groups.Tuple.tuple("torganized-play", "Deleted operative"),
                org.assertj.core.groups.Tuple.tuple("judge", "ruling of the judge"),
                org.assertj.core.groups.Tuple.tuple("torganized-play", "Removed by pseudonymization"),
                org.assertj.core.groups.Tuple.tuple("torganized-play", "Removed by pseudonymization"));
        assertThat(entries).allSatisfy(entry -> {
            assertThat(entry.getCreator()).doesNotContain("former-owner");
            assertThat(entry.getData()).doesNotContain("former-owner");
        });
        assertThat(jdbc.queryForObject("SELECT count(*) FROM history_entry WHERE creator = 'torganized-play'"
                + " AND modified = ?", Integer.class, now)).isEqualTo(3);
        // the entries of other objects stay
        assertThat(jdbc.queryForObject("SELECT count(*) FROM history_entry WHERE creator = 'former-owner'",
                Integer.class)).isEqualTo(1);
    }

    @Test
    void theHistoryIsNeverLoadedWithTheOperativeAndOutlivesIt() {
        Operative operative = Operative.newFor("tester42", CLOCK).toBuilder().name("Quin-Lazy").build();
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
        adapter.save(operative, entry(operative.getId(), "tester42", HistoryType.PUBLIC, "Created operative", now));

        assertThat(adapter.findById(operative.getId())).isPresent();
        adapter.deleteById(operative.getId());

        // no foreign key: the database keeps the entries; DCIS pseudonymizes instead of deleting (ADR-041)
        assertThat(jdbc.queryForObject("SELECT count(*) FROM history_entry WHERE owner_id = ?", Integer.class,
                operative.getId())).isEqualTo(1);
    }

    // ---- factions (ADR-043) ----

    @Test
    void roundTripsFactionsWithTheEntryOfTheChange() {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
        Faction created = Faction.newFor("syn-faction", "SYN Faction", "Synthetic faction.", CLOCK);
        factions.save(created, factionEntry(created.getId(), "Created faction", now));

        Faction loaded = factions.findBySlug("syn-faction").orElseThrow();
        assertThat(loaded.getId()).isEqualTo(created.getId());
        assertThat(loaded.getName()).isEqualTo("SYN Faction");
        assertThat(loaded.getDescription()).isEqualTo("Synthetic faction.");
        assertThat(loaded.getCreated()).isNotNull();
        assertThat(factions.findById(created.getId())).contains(loaded);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM history_entry WHERE owner_type = 'FACTION'"
                + " AND owner_id = ?", Integer.class, created.getId())).isEqualTo(1);

        factions.save(loaded.withDetails("SYN Renamed", null, CLOCK),
                factionEntry(created.getId(), "Modified faction", now));
        assertThat(factions.findById(created.getId()).orElseThrow())
                .satisfies(faction -> {
                    assertThat(faction.getSlug()).isEqualTo("syn-faction");
                    assertThat(faction.getName()).isEqualTo("SYN Renamed");
                    assertThat(faction.getDescription()).isNull();
                });
    }

    @Test
    void deletedFactionsAreNotListedButKeepTheirSlug() {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
        for (String slug : List.of("syn-c", "syn-a", "syn-b")) {
            Faction faction = Faction.newFor(slug, "SYN " + slug, null, CLOCK);
            factions.save(faction, factionEntry(faction.getId(), "Created faction", now));
        }
        Faction deleted = factions.findBySlug("syn-b").orElseThrow().delete(CLOCK);
        factions.save(deleted, factionEntry(deleted.getId(), "Deleted faction", now));

        assertThat(factions.findAllActive()).extracting(Faction::getSlug).containsExactly("syn-a", "syn-c");
        Page<Faction> second = factions.findAllActive(new PageRequest(1, 1));
        assertThat(second.content()).extracting(Faction::getSlug).containsExactly("syn-c");
        assertThat(second.totalElements()).isEqualTo(2);
        assertThat(factions.slugExists("syn-b")).isTrue();
        assertThat(factions.slugExists("syn-free")).isFalse();
        assertThat(factions.findBySlug("syn-b")).hasValueSatisfying(faction ->
                assertThat(faction.isDeleted()).isTrue());

        Faction duplicate = Faction.newFor("syn-b", "SYN again", null, CLOCK);
        assertThatThrownBy(() -> factions.save(duplicate,
                factionEntry(duplicate.getId(), "Created faction", now)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private static HistoryEntry factionEntry(final UUID owner, final String data, final OffsetDateTime created) {
        return HistoryEntry.builder().ownerType(HistoryOwnerType.FACTION).ownerId(owner).creator("test-orga")
                .data(data).created(created).build();
    }

    @Test
    void countsOnlyTheActiveOperativesOfAFaction() {
        adapter.save(operative("syn-faction", "Quin-Active", "aysle", 0));
        adapter.save(operative("syn-faction", "Quin-Retired", "aysle", 0).retire(CLOCK));
        adapter.save(operative("other-faction", "Quin-Other", "aysle", 0));

        assertThat(factions.countActiveOperatives("syn-faction")).isEqualTo(1);
        assertThat(factions.countActiveOperatives("syn-empty")).isZero();
    }

    @Test
    void unknownIdsAreNotFound() {
        assertThat(adapter.findById(UUID.randomUUID())).isEmpty();
    }
}
