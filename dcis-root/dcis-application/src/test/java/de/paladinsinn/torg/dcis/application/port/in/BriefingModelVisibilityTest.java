/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeParticipant;
import de.paladinsinn.torg.dcis.domain.model.OperativeReportDebrief;
import de.paladinsinn.torg.dcis.domain.model.Report;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Who sees and changes missions, briefings, debriefs, reports, and notes to operatives (RBAC and ABAC concepts).
 */
class BriefingModelVisibilityTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-21T10:15:30Z"), ZoneOffset.UTC);
    private static final OffsetDateTime NOW = OffsetDateTime.now(CLOCK);

    private static final UUID COMMANDER_PROFILE = UUID.fromString("00000000-0000-4000-8000-0000000000c1");
    private static final UUID OTHER_COMMANDER_PROFILE = UUID.fromString("00000000-0000-4000-8000-0000000000c2");
    private static final UUID PLAYER_PROFILE = UUID.fromString("00000000-0000-4000-8000-0000000000a1");
    private static final UUID OTHER_PLAYER_PROFILE = UUID.fromString("00000000-0000-4000-8000-0000000000a2");

    private static final OperativeCaller ANONYMOUS = OperativeCaller.anonymous();
    private static final OperativeCaller ORGA = new OperativeCaller("test-orga", Set.of("ORGA"),
            UUID.fromString("00000000-0000-4000-8000-0000000000e1"));
    private static final OperativeCaller JUDGE = new OperativeCaller("test-judge", Set.of("JUDGE"),
            UUID.fromString("00000000-0000-4000-8000-0000000000e2"));
    private static final OperativeCaller ADMIN = new OperativeCaller("test-admin", Set.of("ADMIN"),
            UUID.fromString("00000000-0000-4000-8000-0000000000e3"));
    private static final OperativeCaller COMMANDER =
            new OperativeCaller("test-commander", Set.of("COMMANDER"), COMMANDER_PROFILE);
    private static final OperativeCaller OTHER_COMMANDER =
            new OperativeCaller("test-commander-b", Set.of("COMMANDER"), OTHER_COMMANDER_PROFILE);
    private static final OperativeCaller PLAYER = new OperativeCaller("test-player-a", Set.of("PLAYER"), PLAYER_PROFILE);
    private static final OperativeCaller OTHER_PLAYER =
            new OperativeCaller("test-player-b", Set.of("PLAYER"), OTHER_PLAYER_PROFILE);

    private static final Mission PUBLISHED = Mission.builder().id(UUID.randomUUID()).published(true).build();
    private static final Mission DRAFT = Mission.builder().id(UUID.randomUUID()).published(false).build();
    private static final Briefing BRIEFING = Briefing.builder().id(UUID.randomUUID()).commander(COMMANDER_PROFILE)
            .build();
    private static final Report REPORT = Report.builder().id(UUID.randomUUID()).commander(COMMANDER_PROFILE).build();
    private static final Operative OPERATIVE = Operative.builder().id(UUID.randomUUID()).owner(PLAYER_PROFILE)
            .build();

    // ---- personal ratings ----

    @Test
    void personalRatingsOfABriefingAreReadByTheCommanderTheManagersAndTheHandler() {
        assertThat(List.of(COMMANDER, ORGA, JUDGE, ADMIN))
                .allMatch(caller -> BriefingVisibility.canReadRating(BRIEFING, false, caller));
        assertThat(BriefingVisibility.canReadRating(BRIEFING, true, PLAYER)).isTrue();
        assertThat(BriefingVisibility.canReadRating(BRIEFING, false, PLAYER)).isFalse();
        assertThat(BriefingVisibility.canReadRating(BRIEFING, false, OTHER_COMMANDER)).isFalse();
        assertThat(BriefingVisibility.canReadRating(BRIEFING, true, ANONYMOUS)).isFalse();
    }

    @Test
    void personalRatingsOfAReportAreReadByTheCommanderTheManagersAndTheHandler() {
        assertThat(List.of(COMMANDER, ORGA, JUDGE, ADMIN))
                .allMatch(caller -> ReportVisibility.canReadRating(REPORT, false, caller));
        assertThat(ReportVisibility.canReadRating(REPORT, true, PLAYER)).isTrue();
        assertThat(ReportVisibility.canReadRating(REPORT, false, PLAYER)).isFalse();
        assertThat(ReportVisibility.canReadRating(REPORT, false, OTHER_COMMANDER)).isFalse();
        assertThat(ReportVisibility.canReadRating(REPORT, true, ANONYMOUS)).isFalse();
    }

    // ---- missions ----

    @Test
    void managersManageAndAssignMissionsButOnlyOrgaAndAdminCreateThem() {
        assertThat(List.of(ORGA, JUDGE, ADMIN)).allMatch(MissionVisibility::canManage);
        assertThat(List.of(COMMANDER, PLAYER, ANONYMOUS)).noneMatch(MissionVisibility::canManage);
        assertThat(List.of(ORGA, JUDGE, ADMIN)).allMatch(MissionVisibility::canAssignFactions);
        assertThat(List.of(COMMANDER, PLAYER, ANONYMOUS)).noneMatch(MissionVisibility::canAssignFactions);
        assertThat(List.of(ORGA, ADMIN)).allMatch(MissionVisibility::canCreate);
        assertThat(List.of(JUDGE, COMMANDER, PLAYER, ANONYMOUS)).noneMatch(MissionVisibility::canCreate);
        assertThat(MissionVisibility.MANAGER_ROLES).containsExactlyInAnyOrder("ORGA", "JUDGE", "ADMIN");
    }

    @Test
    void publishedMissionsAreReadByEverybodyUnpublishedOnesByManagers() {
        assertThat(MissionVisibility.canRead(PUBLISHED, ANONYMOUS)).isTrue();
        assertThat(MissionVisibility.canRead(DRAFT, ANONYMOUS)).isFalse();
        assertThat(MissionVisibility.canRead(DRAFT, COMMANDER)).isFalse();
        assertThat(MissionVisibility.canRead(DRAFT, JUDGE)).isTrue();
    }

    // ---- briefings and debriefs ----

    @Test
    void commandersAndManagersCreateBriefingsAndTheCommanderOrAManagerEditsThem() {
        assertThat(BriefingVisibility.canCreate(COMMANDER)).isTrue();
        assertThat(BriefingVisibility.canCreate(JUDGE)).isTrue();
        assertThat(BriefingVisibility.canCreate(PLAYER)).isFalse();
        assertThat(BriefingVisibility.canEdit(BRIEFING, COMMANDER)).isTrue();
        assertThat(BriefingVisibility.canEdit(BRIEFING, ORGA)).isTrue();
        assertThat(BriefingVisibility.canEdit(BRIEFING, OTHER_COMMANDER)).isFalse();
        assertThat(BriefingVisibility.canEdit(BRIEFING, ANONYMOUS)).isFalse();
    }

    @Test
    void signedInUsersReadBriefingsOfPublishedMissionsAndHandlersAlsoOthers() {
        assertThat(BriefingVisibility.canRead(BRIEFING, PUBLISHED, false, PLAYER)).isTrue();
        assertThat(BriefingVisibility.canRead(BRIEFING, PUBLISHED, false, ANONYMOUS)).isFalse();
        assertThat(BriefingVisibility.canRead(BRIEFING, PUBLISHED, true, ANONYMOUS)).isFalse();
        assertThat(BriefingVisibility.canRead(BRIEFING, DRAFT, true, PLAYER)).isTrue();
        assertThat(BriefingVisibility.canRead(BRIEFING, DRAFT, false, PLAYER)).isFalse();
        assertThat(BriefingVisibility.canRead(BRIEFING, DRAFT, false, COMMANDER)).isTrue();
    }

    @Test
    void theCommanderIsSeenByEditorsAndHandlersOfRegisteredOperatives() {
        assertThat(BriefingVisibility.canSeeCommander(BRIEFING, false, COMMANDER)).isTrue();
        assertThat(BriefingVisibility.canSeeCommander(BRIEFING, false, JUDGE)).isTrue();
        assertThat(BriefingVisibility.canSeeCommander(BRIEFING, true, PLAYER)).isTrue();
        assertThat(BriefingVisibility.canSeeCommander(BRIEFING, false, PLAYER)).isFalse();
        assertThat(BriefingVisibility.canSeeCommander(BRIEFING, true, ANONYMOUS)).isFalse();
    }

    @Test
    void handlersRegisterTheirOperativesAndTheCommanderOrAJudgeOrAnAdminConfirmsTheirRegistrations() {
        OperativeParticipant byOwner = OperativeParticipant.tentative(OPERATIVE.getId());
        assertThat(BriefingVisibility.canRegister(BRIEFING, OPERATIVE, PLAYER)).isTrue();
        assertThat(BriefingVisibility.canRegister(BRIEFING, OPERATIVE, OTHER_PLAYER)).isFalse();
        assertThat(BriefingVisibility.canRegister(BRIEFING, OPERATIVE, COMMANDER)).isTrue();
        assertThat(BriefingVisibility.canConfirm(BRIEFING, byOwner, false, COMMANDER)).isTrue();
        assertThat(BriefingVisibility.canConfirm(BRIEFING, byOwner, false, ADMIN)).isTrue();
        assertThat(BriefingVisibility.canConfirm(BRIEFING, byOwner, false, ORGA)).isFalse();
        assertThat(BriefingVisibility.canConfirm(BRIEFING, byOwner, true, PLAYER)).isFalse();
    }

    @Test
    void theDebriefIsReadByEditorsAndSignedInHandlersOfOperatives() {
        assertThat(BriefingVisibility.canReadDebrief(BRIEFING, false, COMMANDER)).isTrue();
        assertThat(BriefingVisibility.canReadDebrief(BRIEFING, true, PLAYER)).isTrue();
        assertThat(BriefingVisibility.canReadDebrief(BRIEFING, false, PLAYER)).isFalse();
        assertThat(BriefingVisibility.canReadDebrief(BRIEFING, true, ANONYMOUS)).isFalse();
        assertThat(BriefingVisibility.COMMANDER_ROLE).isEqualTo("COMMANDER");
    }

    // ---- reports ----

    @Test
    void reportsAreEditedByTheirCommanderAndManagersAndReadByHandlers() {
        assertThat(ReportVisibility.canEdit(REPORT, COMMANDER)).isTrue();
        assertThat(ReportVisibility.canEdit(REPORT, JUDGE)).isTrue();
        assertThat(ReportVisibility.canEdit(REPORT, OTHER_COMMANDER)).isFalse();
        assertThat(ReportVisibility.canRead(REPORT, false, ORGA)).isTrue();
        assertThat(ReportVisibility.canRead(REPORT, true, PLAYER)).isTrue();
        assertThat(ReportVisibility.canRead(REPORT, false, PLAYER)).isFalse();
        assertThat(ReportVisibility.canRead(REPORT, true, ANONYMOUS)).isFalse();
    }

    @Test
    void handlersRegisterForReportsAndTheCommanderOrAJudgeOrAnAdminConfirmsTheirRegistrations() {
        OperativeReportDebrief byOwner = OperativeReportDebrief.tentative(OPERATIVE.getId());
        assertThat(ReportVisibility.canRegister(REPORT, OPERATIVE, PLAYER)).isTrue();
        assertThat(ReportVisibility.canRegister(REPORT, OPERATIVE, OTHER_PLAYER)).isFalse();
        assertThat(ReportVisibility.canRegister(REPORT, OPERATIVE, ORGA)).isTrue();
        assertThat(ReportVisibility.canConfirm(REPORT, byOwner, false, COMMANDER)).isTrue();
        assertThat(ReportVisibility.canConfirm(REPORT, byOwner, false, ORGA)).isFalse();
        assertThat(ReportVisibility.canConfirm(REPORT, byOwner, false, JUDGE)).isTrue();
        assertThat(ReportVisibility.canConfirm(REPORT, byOwner, false, OTHER_COMMANDER)).isFalse();
    }

    // ---- data of the organisation ----

    @Test
    void nobodyButTheManagersChangesBriefingsReportsAndOperativesOfTheOrganisation() {
        Briefing briefing = Briefing.builder().id(UUID.randomUUID()).build();
        Report report = Report.builder().id(UUID.randomUUID()).build();
        Operative operative = Operative.builder().id(UUID.randomUUID()).build();
        OperativeCaller withoutProfile = new OperativeCaller("test-commander", Set.of("COMMANDER", "PLAYER"));

        for (OperativeCaller caller : List.of(COMMANDER, PLAYER, withoutProfile, ANONYMOUS)) {
            assertThat(BriefingVisibility.canEdit(briefing, caller)).isFalse();
            assertThat(BriefingVisibility.canConfirm(briefing,
                    OperativeParticipant.registered(operative.getId(), false, false), false, caller)).isFalse();
            assertThat(BriefingVisibility.canRegister(briefing, operative, caller)).isFalse();
            assertThat(ReportVisibility.canEdit(report, caller)).isFalse();
            assertThat(ReportVisibility.canConfirm(report,
                    OperativeReportDebrief.registered(operative.getId(), false, false), false, caller)).isFalse();
            assertThat(ReportVisibility.canRegister(report, operative, caller)).isFalse();
            assertThat(OperativeVisibility.canEdit(operative, caller)).isFalse();
        }
        assertThat(BriefingVisibility.canEdit(briefing, JUDGE)).isTrue();
        assertThat(ReportVisibility.canEdit(report, ORGA)).isTrue();
        assertThat(OperativeVisibility.canEdit(operative, ADMIN)).isTrue();
    }

    @Test
    void aCallerWithoutProfileOwnsNothingEvenWithTheNameOfTheOwner() {
        OperativeCaller namesake = new OperativeCaller("test-commander", Set.of("COMMANDER", "PLAYER"));

        assertThat(BriefingVisibility.canEdit(BRIEFING, namesake)).isFalse();
        assertThat(BriefingVisibility.canConfirm(BRIEFING, OperativeParticipant.registered(OPERATIVE.getId(), false,
                false), namesake.owns(OPERATIVE.getOwner()), namesake)).isFalse();
        assertThat(ReportVisibility.canEdit(REPORT, namesake)).isFalse();
        assertThat(BriefingVisibility.canRegister(BRIEFING, OPERATIVE, namesake)).isFalse();
        assertThat(OperativeVisibility.canEdit(OPERATIVE, namesake)).isFalse();
    }

    // ---- notes to operatives ----

    @Test
    void onlyOrgaAndAdminManageNotesAndManagersSeeAll() {
        assertThat(List.of(ORGA, ADMIN)).allMatch(NoteToOperativesVisibility::canManage);
        assertThat(List.of(JUDGE, COMMANDER, PLAYER)).noneMatch(NoteToOperativesVisibility::canManage);
        assertThat(List.of(ORGA, JUDGE, ADMIN)).allMatch(NoteToOperativesVisibility::seesAll);
        assertThat(List.of(COMMANDER, PLAYER, ANONYMOUS)).noneMatch(NoteToOperativesVisibility::seesAll);
    }

    @Test
    void publishedNotesAreReadByHandlersOfTheirFactionsAndByCommanders() {
        NoteToOperatives published = NoteToOperatives.builder().faction("syn-alpha").publishDate(NOW).build();
        NoteToOperatives future = NoteToOperatives.builder().faction("syn-alpha").publishDate(NOW.plusSeconds(1))
                .build();

        assertThat(NoteToOperativesVisibility.canRead(published, Set.of("syn-alpha"), PLAYER, CLOCK)).isTrue();
        assertThat(NoteToOperativesVisibility.canRead(published, Set.of("syn-beta"), PLAYER, CLOCK)).isFalse();
        assertThat(NoteToOperativesVisibility.canRead(published, Set.of(), COMMANDER, CLOCK)).isTrue();
        assertThat(NoteToOperativesVisibility.canRead(published, Set.of("syn-alpha"), ANONYMOUS, CLOCK)).isFalse();
        assertThat(NoteToOperativesVisibility.canRead(future, Set.of("syn-alpha"), PLAYER, CLOCK)).isFalse();
        assertThat(NoteToOperativesVisibility.canRead(future, Set.of(), JUDGE, CLOCK)).isTrue();
    }
}
