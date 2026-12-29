/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Debrief;
import de.paladinsinn.torg.dcis.domain.model.OutcomeLevel;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
import de.paladinsinn.torg.dcis.domain.model.Report;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * History owners and actions, filters, exceptions, and read models of the use cases of missions, briefings, debriefs,
 * reports, and notes to operatives.
 */
class BriefingModelPortTest {
    private static final OffsetDateTime DATE = OffsetDateTime.of(2026, 12, 21, 10, 15, 30, 0, ZoneOffset.UTC);
    private static final UUID COMMANDER = UUID.fromString("00000000-0000-4000-8000-0000000000c1");
    private static final UUID OTHER_COMMANDER = UUID.fromString("00000000-0000-4000-8000-0000000000c2");

    // ---- history ----

    @Test
    void briefingsReportsAndDebriefsAreControlledByTheirCommanderMissionsAndNotesByNobody() {
        Mission mission = Mission.builder().id(UUID.randomUUID()).build();
        Briefing briefing = Briefing.builder().id(UUID.randomUUID()).commander(COMMANDER).build();
        Debrief debrief = Debrief.builder().id(UUID.randomUUID()).briefing(briefing.getId()).build();
        Report report = Report.builder().id(UUID.randomUUID()).commander(OTHER_COMMANDER).build();
        NoteToOperatives note = NoteToOperatives.builder().id(UUID.randomUUID()).build();

        assertThat(HistoryOwner.of(mission)).isEqualTo(new HistoryOwner(HistoryOwnerType.MISSION, mission.getId(), null));
        assertThat(HistoryOwner.of(briefing))
                .isEqualTo(new HistoryOwner(HistoryOwnerType.BRIEFING, briefing.getId(), COMMANDER));
        assertThat(HistoryOwner.of(debrief, briefing))
                .isEqualTo(new HistoryOwner(HistoryOwnerType.DEBRIEF, debrief.getId(), COMMANDER));
        assertThat(HistoryOwner.of(report))
                .isEqualTo(new HistoryOwner(HistoryOwnerType.REPORT, report.getId(), OTHER_COMMANDER));
        assertThat(HistoryOwner.of(note))
                .isEqualTo(new HistoryOwner(HistoryOwnerType.NOTE_TO_OPERATIVE, note.getId(), null));
    }

    @Test
    void theNewActionsHaveMessageKeysOfTheirOwn() {
        assertThat(List.of(HistoryAction.RESTORED, HistoryAction.REGISTERED, HistoryAction.CONFIRMED,
                        HistoryAction.DECLINED, HistoryAction.UNREGISTERED, HistoryAction.DEBRIEFED))
                .extracting(HistoryAction::key)
                .containsExactly("history.default.restored", "history.default.registered",
                        "history.default.confirmed", "history.default.declined", "history.default.unregistered",
                        "history.default.debriefed");
    }

    // ---- deleted entries ----

    @Test
    void signedInCallersMayListTheirOwnDeletedEntries() {
        OperativeCaller player = new OperativeCaller("test-player-a", java.util.Set.of("PLAYER"));
        OperativeCaller orga = new OperativeCaller("test-orga", java.util.Set.of("ORGA"));

        assertThat(DeletedEntries.requireOwnOrManager(true, player)).isTrue();
        assertThat(DeletedEntries.requireOwnOrManager(true, orga)).isTrue();
        assertThat(DeletedEntries.requireOwnOrManager(false, player)).isFalse();
        assertThat(DeletedEntries.requireOwnOrManager(false, OperativeCaller.anonymous())).isFalse();
        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> DeletedEntries.requireOwnOrManager(true, OperativeCaller.anonymous()))
                .isInstanceOf(OperativeAccessDeniedException.class);
    }

    // ---- filters ----

    @Test
    void theFiltersMatchActiveEntriesByDefault() {
        UUID mission = UUID.randomUUID();

        assertThat(MissionFilter.all()).isEqualTo(new MissionFilter(null, false));
        assertThat(DebriefFilter.all()).isEqualTo(new DebriefFilter(null, false));
        assertThat(NoteToOperativesFilter.all()).isEqualTo(new NoteToOperativesFilter(null, false));
        assertThat(ReportFilter.all()).isEqualTo(new ReportFilter(null, null, null, false));
        assertThat(ReportFilter.ofCommander(COMMANDER))
                .isEqualTo(new ReportFilter(COMMANDER, null, null, false));
        assertThat(BriefingFilter.all()).isEqualTo(new BriefingFilter(null, null, null, null, false));
        assertThat(BriefingFilter.ofMission(mission)).isEqualTo(new BriefingFilter(mission, null, null, null, false));
        assertThat(BriefingFilter.ofCommander(COMMANDER))
                .isEqualTo(new BriefingFilter(null, COMMANDER, null, null, false));
        assertThat(BriefingFilter.between(DATE, DATE.plusDays(7)))
                .isEqualTo(new BriefingFilter(null, null, DATE, DATE.plusDays(7), false));
        assertThat(BriefingFilter.all().openPlacesOnly()).isFalse();
        assertThat(BriefingFilter.withOpenPlacesFrom(DATE))
                .isEqualTo(new BriefingFilter(null, null, DATE, null, false, true));
    }

    // ---- exceptions ----

    @Test
    void theInvalidDataExceptionsCarryMessagesAndCodes() {
        List<Violation> violations = List.of(Violation.of("name", Violation.REQUIRED),
                Violation.of("operative", Violation.FACTION_MISMATCH, "syn-beta", "syn-alpha"));
        List<Function<List<Violation>, InvalidDataException>> factories = List.of(InvalidMissionException::new,
                InvalidBriefingException::new, InvalidDebriefException::new, InvalidReportException::new,
                InvalidNoteToOperativesException::new);

        for (Function<List<Violation>, InvalidDataException> factory : factories) {
            InvalidDataException exception = factory.apply(violations);

            assertThat(exception.violationCodes()).containsExactlyElementsOf(violations);
            assertThat(exception.getViolations()).containsExactly("name must not be null.",
                    "operative: The operative belongs to the faction syn-beta, the briefing to the faction syn-alpha; "
                            + "the commander must approve explicitly.");
            assertThat(exception).hasMessageContaining("name must not be null.");
        }
    }

    @Test
    void theNotFoundExceptionsNameFactionAndObject() {
        UUID id = UUID.randomUUID();

        for (RuntimeException exception : List.of(new MissionNotFoundException("syn-alpha", id),
                new BriefingNotFoundException("syn-alpha", id), new DebriefNotFoundException("syn-alpha", id),
                new ReportNotFoundException("syn-alpha", id), new NoteToOperativesNotFoundException("syn-alpha", id))) {
            assertThat(exception).hasMessageContaining("syn-alpha").hasMessageContaining(id.toString());
        }
        assertThat(new DebriefExistsException(id)).hasMessageContaining(id.toString());
    }

    @Test
    void aConcurrentChangeNamesTheObjectAndBothVersions() {
        UUID id = UUID.randomUUID();

        ConcurrentChangeException exception = new ConcurrentChangeException(HistoryOwnerType.REPORT, id, 2, 3);

        assertThat(exception.getType()).isEqualTo(HistoryOwnerType.REPORT);
        assertThat(exception.getId()).isEqualTo(id);
        assertThat(exception).hasMessageContaining("expected=2").hasMessageContaining("actual=3")
                .hasMessageContaining(id.toString());
    }

    // ---- read models ----

    @Test
    void theReadModelsCarryTheirValues() {
        UUID id = UUID.randomUUID();
        UUID other = UUID.randomUUID();

        OperativeBriefing briefing = new OperativeBriefing(id, other, "SYN Mission", "syn-alpha", DATE, "SYN location",
                ParticipationStatus.CONFIRMED, true, OutcomeLevel.GOOD, "SYN rating", other, DATE, null);
        assertThat(List.of(briefing.briefing(), briefing.mission(), briefing.missionName(), briefing.faction(),
                briefing.date(), briefing.location(), briefing.status(), briefing.crossFaction(), briefing.success(),
                briefing.successText(), briefing.debrief(), briefing.deleted())).containsExactly(id, other,
                "SYN Mission", "syn-alpha", DATE, "SYN location", ParticipationStatus.CONFIRMED, true, OutcomeLevel.GOOD,
                "SYN rating", other, DATE);

        OperativeReport report = new OperativeReport(id, "SYN Report", "syn-beta", DATE, OutcomeLevel.OUTSTANDING,
                ParticipationStatus.TENTATIVE, false, OutcomeLevel.FAILED, "SYN rating", false, DATE, null);
        assertThat(List.of(report.report(), report.name(), report.faction(), report.date(), report.reportSuccess(),
                report.status(), report.crossFaction(), report.success(), report.successText(), report.ratingVisible(),
                report.deleted())).containsExactly(id, "SYN Report", "syn-beta", DATE, OutcomeLevel.OUTSTANDING,
                ParticipationStatus.TENTATIVE, false, OutcomeLevel.FAILED, "SYN rating", false, DATE);

        ParticipantTile tile = new ParticipantTile(id, "SYN Operative", "syn-alpha", "core-earth", "SYN occupation",
                "https://example.org/syn.png", ClearanceLevel.values()[0], ParticipationStatus.DECLINED, true, true);
        assertThat(List.of(tile.operative(), tile.name(), tile.faction(), tile.cosm(), tile.occupation(),
                tile.portraitUrl(), tile.clearance(), tile.status(), tile.crossFaction(), tile.retired()))
                .containsExactly(id, "SYN Operative", "syn-alpha", "core-earth", "SYN occupation",
                        "https://example.org/syn.png", ClearanceLevel.values()[0], ParticipationStatus.DECLINED, true,
                        true);

        Activity activity = new Activity(ActivityType.REPORT, id, "SYN Report", "syn-alpha", DATE, "SYN location",
                ParticipationStatus.CONFIRMED, true, "GOOD", DATE, null);
        assertThat(List.of(activity.type(), activity.id(), activity.name(), activity.faction(), activity.date(),
                activity.location(), activity.status(), activity.crossFaction(), activity.success(),
                activity.deleted())).containsExactly(ActivityType.REPORT, id, "SYN Report", "syn-alpha", DATE,
                "SYN location", ParticipationStatus.CONFIRMED, true, "GOOD", DATE);
        assertThat(ActivityType.values()).containsExactly(ActivityType.BRIEFING, ActivityType.REPORT);
    }
}
