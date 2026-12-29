/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.liquibase;

import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.InvalidOperativeException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeFilter;
import de.paladinsinn.torg.dcis.data.DcisPersistenceTestSupport;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaBriefingPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaDebriefPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaFactionPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaHistoryPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaMissionPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaOperativePersistenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaProfileReferenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaReportPersistenceAdapter;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeDebrief;
import de.paladinsinn.torg.dcis.domain.model.OperativeParticipant;
import de.paladinsinn.torg.dcis.domain.model.OperativeReportDebrief;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
import de.paladinsinn.torg.dcis.domain.model.Report;
import de.paladinsinn.torg.dcis.domain.model.OutcomeLevel;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static de.paladinsinn.torg.dcis.data.CampaignTestData.ALPHA;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.BASE;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.COMMANDER;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.COMMANDER_2;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.ORGA;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.PLAYER_A;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.PLAYER_B;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.PLAYER_C;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.STRANGER;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.briefing;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.debrief;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.member;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.mission;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.operativeDebrief;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.registration;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.report;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

/**
 * Applies the DCIS Liquibase changelog to PostgreSQL, validates the JPA mapping against it
 * ({@code ddl-auto=validate}) and round-trips operatives through the persistence adapter.
 */
class DcisPersistenceIT extends DcisPersistenceTestSupport {
    private static final UUID TH = UUID.fromString("59e13c3d-c815-4c40-af50-8b788ecb43ff");
    private static final Clock CLOCK = Clock.systemUTC();

    @Autowired
    private JpaOperativePersistenceAdapter adapter;

    @Autowired
    private JpaHistoryPersistenceAdapter history;

    @Autowired
    private JpaProfileReferenceAdapter references;

    @Autowired
    private PlatformTransactionManager transactions;

    @Autowired
    private JpaFactionPersistenceAdapter factions;

    @Autowired
    private JpaMissionPersistenceAdapter missions;

    @Autowired
    private JpaBriefingPersistenceAdapter briefings;

    @Autowired
    private JpaDebriefPersistenceAdapter debriefs;

    @Autowired
    private JpaReportPersistenceAdapter reports;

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
                String.class)).containsExactlyInAnyOrder("dcis_operative", "dcis_operative_debrief",
                "dcis_operative_aud", "dcis_operative_debrief_aud");
    }

    @Test
    void allTablesLiveInTheSchemaDcisNoneInPublic() {
        assertThat(jdbc.queryForObject("SELECT current_schema()", String.class)).isEqualTo("dcis");
        assertThat(jdbc.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = 'dcis'", String.class))
                .contains("dcis_operative", "dcis_mission", "databasechangelog", "databasechangeloglock");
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
                .allMatch(label -> label.matches(
                        "(dcis-data-schema|torg-images|torg-security|torg-persistence)-\\d+\\.\\d+\\.\\d+"));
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
    void roundTripsOperativesWithoutAPersonnelFile() {
        Operative operative = Operative.newFor(PLAYER_A, CLOCK).toBuilder()
                .name("Quin-Sebastian")
                .xp(60)
                .money(250)
                .description("Synthetic description")
                .notes("Synthetic notes")
                .build();

        Operative saved = adapter.save(operative);
        Operative loaded = adapter.findById(saved.getId()).orElseThrow();

        assertThat(loaded.getName()).isEqualTo("Quin-Sebastian");
        assertThat(loaded.getCosm()).isEqualTo(Operative.CORE_EARTH);
        assertThat(loaded.getXp()).isEqualTo(60);
        assertThat(loaded.getMoney()).isEqualTo(250);
        assertThat(loaded.getDescription()).isEqualTo("Synthetic description");
        assertThat(loaded.getNotes()).isEqualTo("Synthetic notes");
        assertThat(loaded.getCreated()).isNotNull();
        // the tables of the former personnel file are dropped (2026-12-21-007-contract, ADR-033)
        assertThat(jdbc.queryForObject("SELECT count(*) FROM information_schema.tables WHERE table_schema = 'dcis'"
                + " AND table_name IN ('dcis_operative_history', 'dcis_operative_report')", Integer.class)).isZero();
        assertThat(adapter.findByIds(List.of(saved.getId(), UUID.randomUUID())))
                .extracting(Operative::getName).containsExactly("Quin-Sebastian");
    }

    @Test
    void roundTripsFactionOccupationAndPortrait() {
        Operative saved = adapter.save(Operative.newFor("other-faction", PLAYER_A, CLOCK).toBuilder()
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

    /** The search shows an operative under exactly the clearance that the operative has, also at each limit. */
    @Test
    void theSearchByClearanceFollowsTheLimitsOfTheLevels() {
        List<Operative> stored = java.util.stream.LongStream.of(-1, 0, 49, 50, 199, 200, 499, 500, 999, 1000, 100_000)
                .mapToObj(xp -> adapter.save(operative("delphi-council", "Limit " + xp, "aysle", xp))).toList();

        for (ClearanceLevel level : ClearanceLevel.values()) {
            assertThat(names(adapter.search("delphi-council", new OperativeFilter("Limit", null, level, false),
                    new PageRequest(0, 50)))).as(level.name()).isNotEmpty().containsExactlyInAnyOrderElementsOf(
                            stored.stream().filter(operative -> operative.getClearance() == level)
                                    .map(Operative::getName).toList());
        }
    }

    @Test
    void updatesAndRetiresExistingOperatives() {
        Operative saved = adapter.save(Operative.newFor(PLAYER_A, CLOCK).toBuilder().name("Quin").build());

        adapter.save(saved.toBuilder().name("Quin-Renamed").build());
        Operative retired = adapter.save(adapter.findById(saved.getId()).orElseThrow().retire(CLOCK));

        assertThat(retired.getName()).isEqualTo("Quin-Renamed");
        assertThat(adapter.findById(saved.getId())).hasValueSatisfying(op -> assertThat(op.isRetired()).isTrue());
    }

    @Test
    void listsAndPagesOperativesOfAnOwner() {
        for (String name : new String[] {"Alpha", "Bravo", "Charlie"}) {
            adapter.save(Operative.newFor(PLAYER_A, CLOCK).toBuilder().name(name).build());
        }
        adapter.save(Operative.newFor(PLAYER_B, CLOCK).toBuilder().name("Delta").build());

        Page<Operative> page = adapter.findByOwner(PLAYER_A, new PageRequest(1, 2));

        assertThat(adapter.findByOwner(PLAYER_A)).hasSize(3);
        assertThat(page.content()).hasSize(1);
        assertThat(page.totalElements()).isEqualTo(3);
        assertThat(page.totalPages()).isEqualTo(2);
        assertThat(adapter.findAll(new PageRequest(0, 10)).totalElements()).isEqualTo(4);
    }

    @Test
    void deletingAnOperativeRemovesItsRegistrationsForBriefingsAndItsDebriefs() {
        Operative leaving = adapter.save(Operative.newFor(PLAYER_A, CLOCK).toBuilder().name("Quin").build());
        Operative staying = adapter.save(Operative.newFor(PLAYER_B, CLOCK).toBuilder().name("Quincy").build());
        Mission mission = missions.save(mission("Syn Mission", BASE, true, ALPHA));
        Briefing briefing = briefings.save(briefing(mission.getId(), ALPHA, COMMANDER, BASE,
                        registration(leaving.getId(), ParticipationStatus.CONFIRMED),
                        registration(staying.getId(), ParticipationStatus.TENTATIVE)));
        debriefs.save(debrief(briefing.getId(), BASE, operativeDebrief(leaving.getId()),
                operativeDebrief(staying.getId())));

        adapter.deleteById(leaving.getId());

        assertThat(adapter.findById(leaving.getId())).isEmpty();
        assertThat(briefings.findById(briefing.getId()).orElseThrow().getTeam())
                .extracting(OperativeParticipant::getOperative).containsExactly(staying.getId());
        assertThat(debriefs.findByBriefing(briefing.getId()).orElseThrow().getTeam())
                .extracting(OperativeDebrief::getOperative).containsExactly(staying.getId());
    }

    @Test
    void deletingAnOperativeRemovesItsRegistrationsForReports() {
        Operative leaving = adapter.save(Operative.newFor(PLAYER_A, CLOCK).toBuilder().name("Quin").build());
        Operative staying = adapter.save(Operative.newFor(PLAYER_B, CLOCK).toBuilder().name("Quincy").build());
        Report report = reports.save(report("Syn Report", ALPHA, COMMANDER, null, BASE,
                        member(leaving.getId(), ParticipationStatus.CONFIRMED)
                                .withDebrief("Synthetic report text", OutcomeLevel.GOOD),
                        member(staying.getId(), ParticipationStatus.TENTATIVE)));

        adapter.deleteById(leaving.getId());

        assertThat(reports.findById(report.getId()).orElseThrow().getTeam())
                .extracting(OperativeReportDebrief::getOperative).containsExactly(staying.getId());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM dcis_report_participant", Integer.class)).isEqualTo(1);
    }

    /** The history entry of a campaign object that an operative test creates on the way. */
    private static HistoryEntry campaignEntry(final HistoryOwnerType ownerType) {
        return HistoryEntry.builder().ownerType(ownerType).ownerId(UUID.randomUUID()).creator(ORGA)
                .data("Created").created(BASE).build();
    }

    @Test
    void namesAreUniqueWithinAnOwner() {
        adapter.save(Operative.newFor(PLAYER_A, CLOCK).toBuilder().name("Quin").build());
        Operative duplicate = Operative.newFor(PLAYER_A, CLOCK).toBuilder().name("Quin").build();

        // the adapter translates the violation of the constraint into the rule violation of the name
        assertThatThrownBy(() -> adapter.save(duplicate)).isInstanceOf(InvalidOperativeException.class);
        assertThat(adapter.existsByOwnerAndName(PLAYER_A, "Quin", null)).isTrue();
        assertThat(adapter.existsByOwnerAndName(PLAYER_A, "quin", null)).isFalse();
        assertThat(adapter.existsByOwnerAndName(PLAYER_A, "Quin", duplicate.getId())).isTrue();
        // the same name of another owner, and of the organisation, is no conflict
        assertThat(adapter.save(Operative.newFor(PLAYER_B, CLOCK).toBuilder().name("Quin").build())).isNotNull();
        assertThat(adapter.save(Operative.newFor((UUID) null, CLOCK).toBuilder().name("Quin").build())).isNotNull();
    }

    @Test
    void anOperativeOfAnUnknownProfileIsRejectedByTheForeignKey() {
        Operative orphan = Operative.newFor(STRANGER, CLOCK).toBuilder().name("Quin-Orphan").build();

        assertThatThrownBy(() -> adapter.save(orphan)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void theNamesOfOwnersCommandersAndCreatorsAreReadFromActiveProfilesOnly() {
        Operative owned = adapter.save(Operative.newFor(PLAYER_A, CLOCK).toBuilder().name("Quin-Owned").build());
        Operative organisation = adapter.save(Operative.newFor((UUID) null, CLOCK).toBuilder().name("Quin-Orga")
                .build());
        Mission mission = missions.save(mission("Syn Mission", BASE, true, ALPHA));
        Briefing briefing = briefings.save(briefing(mission.getId(), ALPHA, COMMANDER, BASE));
        Report report = reports.save(report("Syn Report", ALPHA, COMMANDER, null, BASE));
        history.append(entry(owned.getId(), PLAYER_A, HistoryType.PUBLIC, "written by the owner", BASE));
        history.append(entry(owned.getId(), null, HistoryType.PUBLIC, "written by the organisation", BASE.plusDays(1)));

        // an active profile: the name shows, and the id stays
        assertThat(adapter.findById(owned.getId()).orElseThrow()).satisfies(operative -> {
            assertThat(operative.getOwner()).isEqualTo(PLAYER_A);
            assertThat(operative.getOwnerName()).isEqualTo("SYN Player A");
        });
        assertThat(briefings.findById(briefing.getId()).orElseThrow().getCommanderName()).isEqualTo("SYN Commander");
        assertThat(reports.findById(report.getId()).orElseThrow().getCommanderName()).isEqualTo("SYN Commander");
        assertThat(creators(owned.getId())).containsExactly(tuple(null, null), tuple(PLAYER_A, "SYN Player A"));
        // data of the organisation: no reference, no name
        assertThat(adapter.findById(organisation.getId()).orElseThrow()).satisfies(operative -> {
            assertThat(operative.getOwner()).isNull();
            assertThat(operative.getOwnerName()).isNull();
        });

        // a deactivated profile: the id stays, the name is gone
        deactivate(PLAYER_A);
        deactivate(COMMANDER);
        assertThat(adapter.findById(owned.getId()).orElseThrow()).satisfies(operative -> {
            assertThat(operative.getOwner()).isEqualTo(PLAYER_A);
            assertThat(operative.getOwnerName()).isNull();
        });
        assertThat(briefings.findById(briefing.getId()).orElseThrow()).satisfies(stored -> {
            assertThat(stored.getCommander()).isEqualTo(COMMANDER);
            assertThat(stored.getCommanderName()).isNull();
        });
        assertThat(reports.findById(report.getId()).orElseThrow()).satisfies(stored -> {
            assertThat(stored.getCommander()).isEqualTo(COMMANDER);
            assertThat(stored.getCommanderName()).isNull();
        });
        assertThat(creators(owned.getId())).containsExactly(tuple(null, null), tuple(PLAYER_A, null));
    }

    private List<org.assertj.core.groups.Tuple> creators(final UUID owner) {
        return history.find(HistoryOwnerType.OPERATIVE, owner, EnumSet.allOf(HistoryType.class), null, true,
                new PageRequest(0, 50)).content().stream()
                .map(entry -> tuple(entry.getCreator(), entry.getCreatorName())).toList();
    }

    private static Operative operative(final String faction, final String name, final String cosm, final long xp) {
        return Operative.newFor(faction, PLAYER_A, CLOCK).toBuilder().name(name).cosm(cosm).xp(xp).build();
    }

    private static List<String> names(final Page<Operative> page) {
        return page.content().stream().map(Operative::getName).toList();
    }

    // ---- history of the data objects (ADR-053) ----

    private HistoryEntry entry(final UUID owner, final UUID creator, final HistoryType type, final String data,
                               final OffsetDateTime created) {
        return HistoryEntry.builder().ownerType(HistoryOwnerType.OPERATIVE).ownerId(owner).creator(creator)
                .type(type).data(data).created(created).build();
    }

    private List<String> texts(final UUID owner, final Set<HistoryType> types, final UUID privateCreator,
                               final boolean includeDeleted) {
        return history.find(HistoryOwnerType.OPERATIVE, owner, types, privateCreator, includeDeleted,
                new PageRequest(0, 50)).content().stream().map(HistoryEntry::getData).toList();
    }

    @Test
    void theOperativeAndTheEntryOfItsChangeAreStoredTogether() {
        Operative operative = Operative.newFor(PLAYER_A, CLOCK).toBuilder().name("Quin-History").build();
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);

        // the use case and the history recorder share one transaction (ADR-053)
        TransactionTemplate useCase = new TransactionTemplate(transactions);
        useCase.executeWithoutResult(status -> {
            adapter.save(operative);
            history.append(entry(operative.getId(), PLAYER_A, HistoryType.PUBLIC, "Created operative", now));
        });

        assertThat(adapter.findById(operative.getId())).isPresent();
        assertThat(texts(operative.getId(), EnumSet.allOf(HistoryType.class), null, false))
                .containsExactly("Created operative");
        assertThat(jdbc.queryForObject("SELECT modified = created FROM history_entry", Boolean.class)).isTrue();

        // an entry that can not be stored rolls the change back
        Operative renamed = adapter.findById(operative.getId()).orElseThrow().toBuilder().name("Quin-Rolled").build();
        assertThatThrownBy(() -> useCase.executeWithoutResult(status -> {
            adapter.save(renamed);
            history.append(entry(operative.getId(), STRANGER, HistoryType.PUBLIC, "Modified operative", now));
        })).isInstanceOf(DataIntegrityViolationException.class);
        assertThat(adapter.findById(operative.getId()).orElseThrow().getName()).isEqualTo("Quin-History");
        assertThat(texts(operative.getId(), EnumSet.allOf(HistoryType.class), null, false)).hasSize(1);
    }

    @Test
    void theHistoryShowsTheFirstOwner() {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
        UUID id = adapter.save(Operative.newFor(PLAYER_A, CLOCK).toBuilder().name("Quin-First").build()).getId();
        assertThat(history.isFirstController(HistoryOwnerType.OPERATIVE, id, PLAYER_A)).as("no entry").isFalse();
        history.append(entry(id, PLAYER_A, HistoryType.PUBLIC, "Created operative", now.minusMinutes(5)));
        history.append(entry(id, PLAYER_B, HistoryType.PUBLIC, "Changed owner: from none", now.minusMinutes(4)));

        assertThat(history.isFirstController(HistoryOwnerType.OPERATIVE, id, PLAYER_A)).isTrue();
        assertThat(history.isFirstController(HistoryOwnerType.OPERATIVE, id, PLAYER_B)).isFalse();

        // Only the DCIS writes an entry without creator, so only such an entry shows a former owner.
        history.append(entry(id, null, HistoryType.PRIVATE, "Changed owner: from somebody", now));
        assertThat(history.isFirstController(HistoryOwnerType.OPERATIVE, id, PLAYER_A)).isFalse();
        UUID rewritten = adapter.save(Operative.newFor(PLAYER_A, CLOCK).toBuilder().name("Quin-Second").build()).getId();
        history.append(entry(rewritten, PLAYER_A, HistoryType.PUBLIC, "Created operative", now.minusMinutes(5)));
        history.append(entry(rewritten, null, HistoryType.PUBLIC, HistoryEntry.PSEUDONYMIZED_DATA, now));
        assertThat(history.isFirstController(HistoryOwnerType.OPERATIVE, rewritten, PLAYER_A)).isFalse();
    }

    @Test
    void replacingATextKeepsTheCreatorTheTypeAndTheTime() {
        UUID id = adapter.save(Operative.newFor(PLAYER_A, CLOCK).toBuilder().name("Quin-Erase").build()).getId();
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
        history.append(entry(id, PLAYER_A, HistoryType.PRIVATE, "typed", now.minusMinutes(2)));
        history.append(entry(id, PLAYER_B, HistoryType.PUBLIC, "of somebody else", now.minusMinutes(1)));
        List<HistoryEntry> mine = history.findByCreator(HistoryOwnerType.OPERATIVE, id, PLAYER_A);
        assertThat(mine).extracting(HistoryEntry::getData).containsExactly("typed");

        assertThat(history.replaceTexts(List.of(mine.getFirst().getId()), HistoryEntry.ERASED_DATA, now)).isOne();

        assertThat(history.findByCreator(HistoryOwnerType.OPERATIVE, id, PLAYER_A)).singleElement().satisfies(erased -> {
            assertThat(erased.getData()).isEqualTo("Removed at the deletion of the operative");
            assertThat(erased.getType()).isEqualTo(HistoryType.PRIVATE);
            assertThat(erased.getCreated()).isEqualTo(now.minusMinutes(2));
            assertThat(erased.getModified()).isEqualTo(now);
        });
        assertThat(texts(id, EnumSet.allOf(HistoryType.class), null, true)).contains("of somebody else");
    }

    /** Several assignments one after another, the same handler twice: the last assignment counts (ADR-041). */
    @Test
    void theControllerFindsPrivateEntriesSinceTheAssignmentAndTheOwnOnes() {
        Operative operative = adapter.save(Operative.newFor(PLAYER_A, CLOCK).toBuilder().name("Quin-Since").build());
        assertThat(operative.getOwnerSince()).isEqualTo(operative.getCreated());
        Operative back = adapter.save(adapter.save(operative.assignOwner(PLAYER_B, CLOCK)).assignOwner(PLAYER_A, CLOCK));
        OffsetDateTime since = OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
        UUID id = back.getId();
        adapter.save(back.toBuilder().ownerSince(since).build());
        assertThat(adapter.findById(id).orElseThrow().getOwnerSince()).isEqualTo(since);
        history.append(entry(id, PLAYER_A, HistoryType.PRIVATE, "own of the first time", since.minusMinutes(4)));
        history.append(entry(id, PLAYER_B, HistoryType.PRIVATE, "of the former owner", since.minusMinutes(3)));
        history.append(entry(id, PLAYER_B, HistoryType.PUBLIC, "public", since.minusMinutes(2)));
        history.append(entry(id, null, HistoryType.PRIVATE, "assignment", since));
        history.append(entry(id, ORGA, HistoryType.PRIVATE, "later", since.plusMinutes(1)));
        history.append(entry(id, ORGA, HistoryType.SECRET, "secret", since.plusMinutes(2)));

        assertThat(history.findForController(HistoryOwnerType.OPERATIVE, id, EnumSet.of(HistoryType.PUBLIC), PLAYER_A,
                since, false, new PageRequest(0, 50)).content()).extracting(HistoryEntry::getData)
                .containsExactly("later", "assignment", "public", "own of the first time");
        assertThat(history.findForController(HistoryOwnerType.OPERATIVE, id, EnumSet.noneOf(HistoryType.class),
                PLAYER_A, since, false, new PageRequest(0, 50)).content()).extracting(HistoryEntry::getData)
                .containsExactly("later", "assignment", "own of the first time");
    }

    /** The legal entries of former owners belong to the pages and to the count of the present owner (ADR-053). */
    @Test
    void theControllerFindsEveryPrivateLegalEntryOnThePagesAndInTheCount() {
        UUID id = adapter.save(Operative.newFor(PLAYER_A, CLOCK).toBuilder().name("Quin-Legal").build()).getId();
        OffsetDateTime since = OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
        for (int number = 1; number <= 5; number++) {
            history.append(entry(id, PLAYER_B, HistoryType.PRIVATE, "legal " + number, since.minusDays(number))
                    .toBuilder().legal(true).build());
            history.append(entry(id, PLAYER_B, HistoryType.PRIVATE, "private " + number, since.minusDays(number)));
        }
        history.append(entry(id, PLAYER_B, HistoryType.SECRET, "secret", since.minusDays(1)).toBuilder().legal(true)
                .build());

        List<String> found = new ArrayList<>();
        for (int page = 0; page < 3; page++) {
            var result = history.findForController(HistoryOwnerType.OPERATIVE, id, EnumSet.noneOf(HistoryType.class),
                    PLAYER_A, since, false, new PageRequest(page, 2));
            assertThat(result.totalElements()).isEqualTo(5);
            result.content().forEach(entry -> found.add(entry.getData()));
        }
        assertThat(found).containsExactly("legal 1", "legal 2", "legal 3", "legal 4", "legal 5");
        assertThat(texts(id, EnumSet.of(HistoryType.PUBLIC), PLAYER_A, false)).as("another reader").isEmpty();
    }

    @Test
    void entriesArePagedNewestFirstByTypeCreatorAndDeletion() {
        Operative operative = adapter.save(Operative.newFor(PLAYER_A, CLOCK).toBuilder().name("Quin-Log").build());
        UUID id = operative.getId();
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
        history.append(entry(id, ORGA, HistoryType.SECRET, "secret", now.minusMinutes(4)));
        history.append(entry(id, PLAYER_B, HistoryType.PRIVATE, "private-handler", now.minusMinutes(3)));
        history.append(entry(id, COMMANDER_2, HistoryType.PRIVATE, "private-other", now.minusMinutes(2)));
        history.append(entry(id, PLAYER_A, HistoryType.PUBLIC, "public", now.minusMinutes(1)));
        history.append(entry(id, ORGA, HistoryType.PUBLIC, "deleted", now).toBuilder().deleted(now).build());
        history.append(entry(UUID.randomUUID(), ORGA, HistoryType.PUBLIC, "other operative", now));
        history.append(HistoryEntry.builder().ownerType(HistoryOwnerType.MISSION).ownerId(id).creator(ORGA)
                .data("other kind").created(now).build());

        assertThat(texts(id, EnumSet.allOf(HistoryType.class), null, false))
                .containsExactly("public", "private-other", "private-handler", "secret");
        assertThat(texts(id, EnumSet.allOf(HistoryType.class), null, true))
                .containsExactly("deleted", "public", "private-other", "private-handler", "secret");
        assertThat(texts(id, EnumSet.of(HistoryType.PUBLIC), PLAYER_B, false))
                .containsExactly("public", "private-handler");
        assertThat(texts(id, EnumSet.noneOf(HistoryType.class), PLAYER_B, false)).containsExactly("private-handler");
        assertThat(texts(id, EnumSet.noneOf(HistoryType.class), null, false)).isEmpty();
        Page<HistoryEntry> second = history.find(HistoryOwnerType.OPERATIVE, id, EnumSet.allOf(HistoryType.class),
                null, false, new PageRequest(1, 3));
        assertThat(second.content()).extracting(HistoryEntry::getData).containsExactly("secret");
        assertThat(second.totalElements()).isEqualTo(4);
        assertThat(second.content().getFirst().getModified()).isEqualTo(now.minusMinutes(4));
    }

    @Test
    void thePseudonymizationRemovesTheFormerOwnerFromTheHistoryAtomically() {
        Operative operative = Operative.newFor(PLAYER_C, CLOCK).toBuilder().name("Quin-Former").build();
        UUID id = operative.getId();
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
        adapter.save(operative);
        history.append(entry(id, PLAYER_C, HistoryType.PUBLIC, "Created operative", now.minusMinutes(3)));
        history.append(entry(id, PLAYER_C, HistoryType.PRIVATE, "note of the former owner", now.minusMinutes(2)));
        history.append(entry(id, COMMANDER, HistoryType.SECRET, "ruling of the commander", now.minusMinutes(1)));
        history.append(entry(UUID.randomUUID(), PLAYER_C, HistoryType.PUBLIC, "other operative", now));
        Operative stored = adapter.findById(id).orElseThrow();
        assertThat(stored.getOwner()).isEqualTo(PLAYER_C);

        // The erasure joins the transaction of the purge (ADR-053): a later failure of the purge rolls back both.
        TransactionTemplate useCase = new TransactionTemplate(transactions);
        assertThatThrownBy(() -> useCase.executeWithoutResult(status -> pseudonymize(stored, now,
                entry(id, STRANGER, HistoryType.PUBLIC, "Deleted operative", now))))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(adapter.findById(id).orElseThrow().getOwner()).isEqualTo(PLAYER_C);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM history_entry WHERE creator_profile_id = ?",
                Integer.class, PLAYER_C)).isEqualTo(3);

        useCase.executeWithoutResult(status -> pseudonymize(stored, now,
                entry(id, null, HistoryType.PUBLIC, "Deleted operative", now)));

        assertThat(adapter.findById(id).orElseThrow().getOwner()).isNull();
        List<HistoryEntry> entries = history.find(HistoryOwnerType.OPERATIVE, id, EnumSet.allOf(HistoryType.class),
                null, true, new PageRequest(0, 50)).content();
        assertThat(entries).extracting(HistoryEntry::getCreator, HistoryEntry::getData).containsExactly(
                org.assertj.core.groups.Tuple.tuple(null, "Deleted operative"),
                org.assertj.core.groups.Tuple.tuple(COMMANDER, "ruling of the commander"),
                org.assertj.core.groups.Tuple.tuple(null, "Removed by pseudonymization"),
                org.assertj.core.groups.Tuple.tuple(null, "Removed by pseudonymization"));
        assertThat(entries).allSatisfy(entry -> assertThat(entry.getData()).doesNotContain("former owner"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM history_entry WHERE owner_id = ?"
                + " AND creator_profile_id IS NULL AND modified = ?", Integer.class, id, now)).isEqualTo(3);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM history_entry WHERE creator_profile_id = ?",
                Integer.class, PLAYER_C)).as("the entries of the profile about other objects are rewritten too").isZero();
    }

    /** The steps before the purge of the owner: the operative loses its owner, and the entries lose their creator. */
    private void pseudonymize(final Operative stored, final OffsetDateTime now, final HistoryEntry entry) {
        adapter.save(stored.releaseToOrganisation(CLOCK));
        references.release(PLAYER_C, HistoryEntry.PSEUDONYMIZED_DATA, now);
        history.append(entry);
    }

    @Test
    void theHistoryIsNeverLoadedWithTheOperativeAndOutlivesIt() {
        Operative operative = Operative.newFor(PLAYER_A, CLOCK).toBuilder().name("Quin-Lazy").build();
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
        adapter.save(operative);
        history.append(entry(operative.getId(), PLAYER_A, HistoryType.PUBLIC, "Created operative", now));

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
        Faction created = Faction.newFor("syn-faction", "SYN Faction", "Synthetic faction.", "tharkold", TH, "SYN System", CLOCK);
        factions.save(created);
        history.append(factionEntry(created.getId(), "Created faction", now));

        Faction loaded = factions.findBySlug("syn-faction").orElseThrow();
        assertThat(loaded.getId()).isEqualTo(created.getId());
        assertThat(loaded.getName()).isEqualTo("SYN Faction");
        assertThat(loaded.getDescription()).isEqualTo("Synthetic faction.");
        assertThat(loaded.getCosm()).isEqualTo("tharkold");
        assertThat(loaded.getCosmId()).isEqualTo(TH);
        assertThat(loaded.getSystemName()).isEqualTo("SYN System");
        assertThat(loaded.getCreated()).isNotNull();
        assertThat(factions.findById(created.getId())).contains(loaded);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM history_entry WHERE owner_type = 'FACTION'"
                + " AND owner_id = ?", Integer.class, created.getId())).isEqualTo(1);

        factions.save(loaded.withDetails("SYN Renamed", null, null, CLOCK));
        history.append(factionEntry(created.getId(), "Modified faction", now));
        assertThat(factions.findById(created.getId()).orElseThrow())
                .satisfies(faction -> {
                    assertThat(faction.getSlug()).isEqualTo("syn-faction");
                    assertThat(faction.getName()).isEqualTo("SYN Renamed");
                    assertThat(faction.getDescription()).isNull();
                    assertThat(faction.getSystemName()).isNull();
                    assertThat(faction.getCosm()).isEqualTo("tharkold");
                    assertThat(faction.getCosmId()).isEqualTo(TH);
                });
    }

    @Test
    void deletedFactionsAreNotListedButKeepTheirSlug() {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
        for (String slug : List.of("syn-c", "syn-a", "syn-b")) {
            Faction faction = Faction.newFor(slug, "SYN " + slug, null, "core-earth", Faction.DEFAULT_COSM_ID, null, CLOCK);
            factions.save(faction);
        }
        Faction deleted = factions.findBySlug("syn-b").orElseThrow().delete(CLOCK);
        factions.save(deleted);

        assertThat(factions.findAllActive()).extracting(Faction::getSlug).containsExactly("syn-a", "syn-c");
        Page<Faction> second = factions.findAllActive(new PageRequest(1, 1));
        assertThat(second.content()).extracting(Faction::getSlug).containsExactly("syn-c");
        assertThat(second.totalElements()).isEqualTo(2);
        assertThat(factions.slugExists("syn-b")).isTrue();
        assertThat(factions.slugExists("syn-free")).isFalse();
        assertThat(factions.findBySlug("syn-b")).hasValueSatisfying(faction ->
                assertThat(faction.isDeleted()).isTrue());

        Faction duplicate = Faction.newFor("syn-b", "SYN again", null, "core-earth", Faction.DEFAULT_COSM_ID, null, CLOCK);
        assertThatThrownBy(() -> factions.save(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private static HistoryEntry factionEntry(final UUID owner, final String data, final OffsetDateTime created) {
        return HistoryEntry.builder().ownerType(HistoryOwnerType.FACTION).ownerId(owner).creator(ORGA)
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
