/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.data.DcisPersistenceTestSupport;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Debrief;
import de.paladinsinn.torg.dcis.domain.model.OutcomeLevel;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeDebrief;
import de.paladinsinn.torg.dcis.domain.model.OperativeParticipant;
import de.paladinsinn.torg.dcis.domain.model.OperativeReportDebrief;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
import de.paladinsinn.torg.dcis.domain.model.Report;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Period;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static de.paladinsinn.torg.dcis.data.CampaignTestData.ALPHA;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.BASE;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.BETA;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.CLOCK;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.COMMANDER;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.ORGA;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.PLAYER_A;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.PLAYER_B;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.STRANGER;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.briefing;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.debrief;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.entry;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.member;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.mission;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.note;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.operativeDebrief;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.registration;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.report;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

/**
 * Round-trips missions, briefings, debriefs, reports, and notes to operatives through their persistence adapters
 * against PostgreSQL: all fields, the element collections, the version for optimistic locking, and the history entry
 * that is stored in the same transaction (ADR-053).
 */
class CampaignPersistenceIT extends DcisPersistenceTestSupport {
    @Autowired
    private JpaOperativePersistenceAdapter operatives;

    @Autowired
    private JpaMissionPersistenceAdapter missions;

    @Autowired
    private JpaBriefingPersistenceAdapter briefings;

    @Autowired
    private JpaDebriefPersistenceAdapter debriefs;

    @Autowired
    private JpaReportPersistenceAdapter reports;

    @Autowired
    private JpaNoteToOperativesPersistenceAdapter notes;

    @Autowired
    private JpaHistoryPersistenceAdapter history;

    @Autowired
    private PlatformTransactionManager transactions;

    private Operative playerA;
    private Operative playerB;

    @BeforeEach
    void createOperatives() {
        playerA = operatives.save(Operative.newFor(ALPHA, PLAYER_A, CLOCK).toBuilder().name("Syn-A").build());
        playerB = operatives.save(Operative.newFor(ALPHA, PLAYER_B, CLOCK).toBuilder().name("Syn-B").build());
    }

    @Test
    void roundTripsMissionsWithTheirFactionsPeriodVersionAndHistory() {
        Mission mission = mission("Syn Mission", BASE, true, ALPHA, BETA).toBuilder()
                .period(Period.of(0, 2, 14)).driveThruUrl("https://example.org/syn-mission").build();

        Mission saved = missions.save(mission);
        history.append(entry(HistoryOwnerType.MISSION, mission.getId(), ORGA, "Created mission"));
        Mission loaded = missions.findById(mission.getId()).orElseThrow();

        assertThat(saved.getVersion()).isZero();
        assertThat(loaded.getVersion()).isZero();
        assertThat(loaded.getName()).isEqualTo("Syn Mission");
        assertThat(loaded.getDescription()).isEqualTo("Synthetic description of Syn Mission.");
        assertThat(loaded.getFactions()).containsExactlyInAnyOrder(ALPHA, BETA);
        assertThat(loaded.getStart()).isAtSameInstantAs(BASE);
        assertThat(loaded.getPeriod()).isEqualTo(Period.of(0, 2, 14));
        assertThat(loaded.isPublished()).isTrue();
        assertThat(loaded.getDriveThruUrl()).isEqualTo("https://example.org/syn-mission");
        assertThat(loaded.getSuccessCriteria()).isEqualTo("Synthetic success.");
        assertThat(loaded.getGoodSuccessCriteria()).isEqualTo("Synthetic good success.");
        assertThat(loaded.getOutstandingSuccessCriteria()).isEqualTo("Synthetic outstanding success.");
        assertThat(loaded.getCreated()).isAtSameInstantAs(BASE);
        assertThat(loaded.isDeleted()).isFalse();
        assertThat(entries(HistoryOwnerType.MISSION, mission.getId())).containsExactly("Created mission");

        Mission changed = missions.save(loaded.withFactions(Set.of(BETA), CLOCK).delete(CLOCK));
        history.append(entry(HistoryOwnerType.MISSION, mission.getId(), ORGA, "Deleted mission"));

        assertThat(changed.getVersion()).isEqualTo(1);
        assertThat(missions.findById(mission.getId()).orElseThrow()).satisfies(stored -> {
            assertThat(stored.getVersion()).isEqualTo(1);
            assertThat(stored.getFactions()).containsExactly(BETA);
            assertThat(stored.isDeleted()).isTrue();
        });
        assertThat(missions.findByIds(List.of(mission.getId(), UUID.randomUUID()))).extracting(Mission::getId)
                .containsExactly(mission.getId());
        assertThat(entries(HistoryOwnerType.MISSION, mission.getId()))
                .containsExactlyInAnyOrder("Created mission", "Deleted mission");
    }

    @Test
    void aMissionChangeWithAFailingEntryIsRolledBack() {
        Mission mission = mission("Syn Mission", BASE, false, ALPHA);
        missions.save(mission);
        history.append(entry(HistoryOwnerType.MISSION, mission.getId(), ORGA, "Created mission"));

        Mission renamed = missions.findById(mission.getId()).orElseThrow().toBuilder().name("Syn Rolled").build();
        assertThatThrownBy(() -> inOneTransaction(() -> {
            missions.save(renamed);
            history.append(entry(HistoryOwnerType.MISSION, mission.getId(), STRANGER, "Modified mission"));
        }))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThat(missions.findById(mission.getId()).orElseThrow()).satisfies(stored -> {
            assertThat(stored.getName()).isEqualTo("Syn Mission");
            assertThat(stored.getVersion()).isZero();
        });
        assertThat(entries(HistoryOwnerType.MISSION, mission.getId())).containsExactly("Created mission");

        Mission fresh = mission("Syn Never Stored", BASE, false, ALPHA);
        assertThatThrownBy(() -> inOneTransaction(() -> {
            missions.save(fresh);
            history.append(entry(HistoryOwnerType.MISSION, fresh.getId(), STRANGER, "x"));
        }))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(missions.findById(fresh.getId())).isEmpty();
    }

    @Test
    void roundTripsBriefingsWithTheirTeamVersionAndHistory() {
        Mission mission = storedMission();
        Briefing briefing = briefing(mission.getId(), ALPHA, COMMANDER, BASE.plusDays(1),
                registration(playerA.getId(), ParticipationStatus.TENTATIVE),
                registration(playerB.getId(), ParticipationStatus.CONFIRMED));

        briefings.save(briefing);
        history.append(entry(HistoryOwnerType.BRIEFING, briefing.getId(), COMMANDER, "Created"));
        Briefing loaded = briefings.findById(briefing.getId()).orElseThrow();

        assertThat(loaded.getVersion()).isZero();
        assertThat(loaded.getMission()).isEqualTo(mission.getId());
        assertThat(loaded.getFaction()).isEqualTo(ALPHA);
        assertThat(loaded.getCommander()).isEqualTo(COMMANDER);
        assertThat(loaded.getDate()).isAtSameInstantAs(BASE.plusDays(1));
        assertThat(loaded.getLocation()).isEqualTo("Synthetic table");
        assertThat(loaded.getMaxOperatives()).isEqualTo(Briefing.DEFAULT_MAX_OPERATIVES);
        assertThat(loaded.getReservedPlaces()).isZero();
        assertThat(loaded.getTeam()).extracting(OperativeParticipant::getOperative, OperativeParticipant::getStatus)
                .containsExactlyInAnyOrder(tuple(playerA.getId(), ParticipationStatus.TENTATIVE),
                        tuple(playerB.getId(), ParticipationStatus.CONFIRMED));
        assertThat(entries(HistoryOwnerType.BRIEFING, briefing.getId())).containsExactly("Created");

        // a changed status of a registration, a removed registration, and changed details
        Briefing changed = loaded
                .withParticipant(registration(playerA.getId(), ParticipationStatus.DECLINED), CLOCK)
                .withoutParticipant(playerB.getId(), CLOCK)
                .toBuilder().location("Synthetic table 2").maxOperatives(7).reservedPlaces(2).build();
        assertThat(briefings.save(changed).getVersion()).isEqualTo(1);
        history.append(entry(HistoryOwnerType.BRIEFING, briefing.getId(), COMMANDER, "Modified"));

        assertThat(briefings.findById(briefing.getId()).orElseThrow()).satisfies(stored -> {
            assertThat(stored.getVersion()).isEqualTo(1);
            assertThat(stored.getLocation()).isEqualTo("Synthetic table 2");
            assertThat(stored.getMaxOperatives()).isEqualTo(7);
            assertThat(stored.getReservedPlaces()).isEqualTo(2);
            assertThat(stored.getTeam()).extracting(OperativeParticipant::getOperative, OperativeParticipant::getStatus)
                    .containsExactly(tuple(playerA.getId(), ParticipationStatus.DECLINED));
        });
    }

    @Test
    void roundTripsTheConsentsOfTheRegistrationsOfBriefingsAndReports() {
        Mission mission = storedMission();
        Briefing briefing = briefing(mission.getId(), ALPHA, COMMANDER, BASE.plusDays(1),
                OperativeParticipant.registered(playerA.getId(), false, true),
                OperativeParticipant.registered(playerB.getId(), false, false));
        Report report = report("Syn Consents", ALPHA, COMMANDER, null, BASE.plusDays(2),
                OperativeReportDebrief.registered(playerA.getId(), false, true),
                OperativeReportDebrief.registered(playerB.getId(), true, false));

        briefings.save(briefing);
        reports.save(report);

        assertThat(briefings.findById(briefing.getId()).orElseThrow().getTeam())
                .extracting(OperativeParticipant::getOperative, OperativeParticipant::isOwnerConsent,
                        OperativeParticipant::isCommanderConsent)
                .containsExactlyInAnyOrder(tuple(playerA.getId(), false, true), tuple(playerB.getId(), false, false));
        assertThat(reports.findById(report.getId()).orElseThrow().getTeam())
                .extracting(OperativeReportDebrief::getOperative, OperativeReportDebrief::isOwnerConsent,
                        OperativeReportDebrief::isCommanderConsent)
                .containsExactlyInAnyOrder(tuple(playerA.getId(), false, true), tuple(playerB.getId(), true, false));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM dcis_briefing_participant WHERE briefing_id = ?"
                + " AND commander_consent AND NOT owner_consent", Integer.class, briefing.getId())).isEqualTo(1);
    }

    @Test
    void aBriefingWithAFailingEntryIsNotStored() {
        Briefing briefing = briefing(storedMission().getId(), ALPHA, COMMANDER, BASE,
                registration(playerA.getId(), ParticipationStatus.TENTATIVE));

        assertThatThrownBy(() -> inOneTransaction(() -> {
            briefings.save(briefing);
            history.append(entry(HistoryOwnerType.BRIEFING, briefing.getId(), STRANGER, "Created"));
        }))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThat(briefings.findById(briefing.getId())).isEmpty();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM dcis_briefing_participant", Integer.class)).isZero();
    }

    @Test
    void roundTripsDebriefsWithTheDebriefsOfTheirOperatives() {
        Briefing briefing = storedBriefing();
        Debrief debrief = debrief(briefing.getId(), BASE.plusDays(2), operativeDebrief(playerA.getId()));

        debriefs.save(debrief);
        history.append(entry(HistoryOwnerType.DEBRIEF, debrief.getId(), COMMANDER, "Created"));
        Debrief loaded = debriefs.findById(debrief.getId()).orElseThrow();

        assertThat(loaded.getVersion()).isZero();
        assertThat(loaded.getBriefing()).isEqualTo(briefing.getId());
        assertThat(loaded.getSuccess()).isEqualTo(OutcomeLevel.GOOD);
        assertThat(loaded.getDescription()).isEqualTo("Synthetic debrief.");
        assertThat(loaded.getCreated()).isAtSameInstantAs(BASE.plusDays(2));
        assertThat(loaded.getTeam()).extracting(OperativeDebrief::getOperative, OperativeDebrief::getDescription,
                        OperativeDebrief::getSuccess)
                .containsExactly(tuple(playerA.getId(), "Synthetic debrief of the operative.",
                        OutcomeLevel.OUTSTANDING));
        assertThat(entries(HistoryOwnerType.DEBRIEF, debrief.getId())).containsExactly("Created");

        Debrief changed = loaded.withDetailsOf(debrief(briefing.getId(), BASE, operativeDebrief(playerB.getId()))
                .toBuilder().success(OutcomeLevel.SUCCESS).build(), CLOCK);
        debriefs.save(changed);
        history.append(entry(HistoryOwnerType.DEBRIEF, debrief.getId(), COMMANDER, "Modified"));

        assertThat(debriefs.findById(debrief.getId()).orElseThrow()).satisfies(stored -> {
            assertThat(stored.getVersion()).isEqualTo(1);
            assertThat(stored.getSuccess()).isEqualTo(OutcomeLevel.SUCCESS);
            assertThat(stored.getTeam()).extracting(OperativeDebrief::getOperative).containsExactly(playerB.getId());
        });
    }

    @Test
    void aBriefingHasAtMostOneDebriefAndAFailingEntryStoresNone() {
        Briefing briefing = storedBriefing();
        Debrief first = debrief(briefing.getId(), BASE);
        debriefs.save(first);
        history.append(entry(HistoryOwnerType.DEBRIEF, first.getId(), COMMANDER, "Created"));

        Debrief second = debrief(briefing.getId(), BASE);
        assertThatThrownBy(() -> inOneTransaction(() -> {
            debriefs.save(second);
            history.append(entry(HistoryOwnerType.DEBRIEF, second.getId(), COMMANDER, "Created"));
        }))
                .isInstanceOf(DataIntegrityViolationException.class);

        Debrief failing = debrief(storedBriefing().getId(), BASE);
        assertThatThrownBy(() -> inOneTransaction(() -> {
            debriefs.save(failing);
            history.append(entry(HistoryOwnerType.DEBRIEF, failing.getId(), STRANGER, "Created"));
        }))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThat(debriefs.findById(second.getId())).isEmpty();
        assertThat(debriefs.findById(failing.getId())).isEmpty();
        assertThat(entries(HistoryOwnerType.DEBRIEF, second.getId())).isEmpty();
    }

    @Test
    void roundTripsReportsWithTheirOperativesNoteVersionAndHistory() {
        NoteToOperatives note = storedNote();
        Report report = report("Syn Report", ALPHA, COMMANDER, note.getId(), BASE.plusDays(3),
                member(playerA.getId(), ParticipationStatus.CONFIRMED)
                        .withDebrief("Synthetic report text", OutcomeLevel.OUTSTANDING),
                member(playerB.getId(), ParticipationStatus.TENTATIVE));

        reports.save(report);
        history.append(entry(HistoryOwnerType.REPORT, report.getId(), COMMANDER, "Created"));
        Report loaded = reports.findById(report.getId()).orElseThrow();

        assertThat(loaded.getVersion()).isZero();
        assertThat(loaded.getName()).isEqualTo("Syn Report");
        assertThat(loaded.getCommander()).isEqualTo(COMMANDER);
        assertThat(loaded.getFaction()).isEqualTo(ALPHA);
        assertThat(loaded.getNote()).isEqualTo(note.getId());
        assertThat(loaded.getDate()).isAtSameInstantAs(BASE.plusDays(3));
        assertThat(loaded.getSuccess()).isEqualTo(OutcomeLevel.SUCCESS);
        assertThat(loaded.getTeam()).extracting(OperativeReportDebrief::getOperative,
                        OperativeReportDebrief::getStatus, OperativeReportDebrief::getDescription,
                        OperativeReportDebrief::getSuccess)
                .containsExactlyInAnyOrder(
                        tuple(playerA.getId(), ParticipationStatus.CONFIRMED, "Synthetic report text",
                                OutcomeLevel.OUTSTANDING),
                        tuple(playerB.getId(), ParticipationStatus.TENTATIVE, null, null));
        assertThat(entries(HistoryOwnerType.REPORT, report.getId())).containsExactly("Created");

        Report changed = loaded.withMember(member(playerB.getId(), ParticipationStatus.CONFIRMED)
                        .withDebrief("Synthetic later text", OutcomeLevel.FAILED), CLOCK)
                .toBuilder().note(null).build();
        reports.save(changed);
        history.append(entry(HistoryOwnerType.REPORT, report.getId(), COMMANDER, "Modified"));

        assertThat(reports.findById(report.getId()).orElseThrow()).satisfies(stored -> {
            assertThat(stored.getVersion()).isEqualTo(1);
            assertThat(stored.getNote()).isNull();
            assertThat(stored.member(playerB.getId())).hasValueSatisfying(member -> {
                assertThat(member.getStatus()).isEqualTo(ParticipationStatus.CONFIRMED);
                assertThat(member.getSuccess()).isEqualTo(OutcomeLevel.FAILED);
            });
        });

        Report failing = report("Syn Failing", ALPHA, COMMANDER, null, BASE);
        assertThatThrownBy(() -> inOneTransaction(() -> {
            reports.save(failing);
            history.append(entry(HistoryOwnerType.REPORT, failing.getId(), STRANGER, "x"));
        }))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(reports.findById(failing.getId())).isEmpty();
    }

    @Test
    void roundTripsNotesToOperativesWithTheirFactionsPeriodVersionAndHistory() {
        NoteToOperatives note = note("Syn Note", BASE.minusDays(1), ALPHA, BETA).toBuilder()
                .internalNote("Synthetic internal note.").start(BASE).period(Period.ofWeeks(2)).build();

        notes.save(note);
        history.append(entry(HistoryOwnerType.NOTE_TO_OPERATIVE, note.getId(), ORGA, "Created"));
        NoteToOperatives loaded = notes.findById(note.getId()).orElseThrow();

        assertThat(loaded.getVersion()).isZero();
        assertThat(loaded.getName()).isEqualTo("Syn Note");
        assertThat(loaded.getFactions()).containsExactlyInAnyOrder(ALPHA, BETA);
        assertThat(loaded.getDescription()).isEqualTo("Synthetic description of Syn Note.");
        assertThat(loaded.getInternalNote()).isEqualTo("Synthetic internal note.");
        assertThat(loaded.getPublishDate()).isAtSameInstantAs(BASE.minusDays(1));
        assertThat(loaded.getStart()).isAtSameInstantAs(BASE);
        assertThat(loaded.getPeriod()).isEqualTo(Period.ofDays(14));
        assertThat(entries(HistoryOwnerType.NOTE_TO_OPERATIVE, note.getId())).containsExactly("Created");

        notes.save(loaded.withFactions(Set.of(ALPHA), CLOCK).toBuilder().internalNote(null).build());
        history.append(entry(HistoryOwnerType.NOTE_TO_OPERATIVE, note.getId(), ORGA, "Modified"));

        assertThat(notes.findById(note.getId()).orElseThrow()).satisfies(stored -> {
            assertThat(stored.getVersion()).isEqualTo(1);
            assertThat(stored.getFactions()).containsExactly(ALPHA);
            assertThat(stored.getInternalNote()).isNull();
        });

        NoteToOperatives failing = note("Syn Failing", BASE, ALPHA);
        assertThatThrownBy(() -> inOneTransaction(() -> {
            notes.save(failing);
            history.append(entry(HistoryOwnerType.NOTE_TO_OPERATIVE, failing.getId(), STRANGER, "x"));
        }))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(notes.findById(failing.getId())).isEmpty();
    }

    @Test
    void unknownIdsAreNotFound() {
        UUID unknown = UUID.randomUUID();

        assertThat(missions.findById(unknown)).isEmpty();
        assertThat(briefings.findById(unknown)).isEmpty();
        assertThat(debriefs.findById(unknown)).isEmpty();
        assertThat(debriefs.findByBriefing(unknown)).isEmpty();
        assertThat(reports.findById(unknown)).isEmpty();
        assertThat(notes.findById(unknown)).isEmpty();
    }

    private Mission storedMission() {
        Mission mission = mission("Syn Mission " + UUID.randomUUID(), BASE, true, ALPHA);
        Mission saved = missions.save(mission);
        history.append(entry(HistoryOwnerType.MISSION, mission.getId(), ORGA, "Created"));
        return saved;
    }

    private Briefing storedBriefing() {
        Briefing briefing = briefing(storedMission().getId(), ALPHA, COMMANDER, BASE,
                registration(playerA.getId(), ParticipationStatus.CONFIRMED));
        Briefing saved = briefings.save(briefing);
        history.append(entry(HistoryOwnerType.BRIEFING, briefing.getId(), COMMANDER, "Created"));
        return saved;
    }

    private NoteToOperatives storedNote() {
        NoteToOperatives note = note("Syn Note", BASE, ALPHA);
        NoteToOperatives saved = notes.save(note);
        history.append(entry(HistoryOwnerType.NOTE_TO_OPERATIVE, note.getId(), ORGA, "Created"));
        return saved;
    }

    /** The use case and the history recorder share one transaction (ADR-053). */
    private void inOneTransaction(final Runnable steps) {
        new TransactionTemplate(transactions).executeWithoutResult(status -> steps.run());
    }

    private List<String> entries(final HistoryOwnerType ownerType, final UUID ownerId) {
        return jdbc.queryForList("SELECT data FROM history_entry WHERE owner_type = ? AND owner_id = ? ORDER BY data",
                String.class, ownerType.name(), ownerId);
    }
}
