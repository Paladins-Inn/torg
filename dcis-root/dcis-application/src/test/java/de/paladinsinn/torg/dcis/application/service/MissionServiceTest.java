/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidMissionException;
import de.paladinsinn.torg.dcis.application.port.in.MissionFilter;
import de.paladinsinn.torg.dcis.application.port.in.MissionNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.ImageReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.MissionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePortraitPort;
import de.paladinsinn.torg.dcis.domain.model.Campaign;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.MissionPolicy;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.MissionEvent;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.MissionShown;

import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ADMIN;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ALPHA;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ANONYMOUS;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.BETA;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.CATALOG;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.CLOCK;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.COMMANDER;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.EARLIER;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.JUDGE;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.NOW;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ORGA;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.PLAYER_A;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.UNKNOWN;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Roles, tenants (ADR-043), deleted entries (ADR-007), and history entries (ADR-053) of the mission use cases.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class MissionServiceTest {
    private static final PageRequest PAGE = new PageRequest(0, 20);

    @Mock
    private MissionPersistencePort persistence;
    @Mock
    private HistoryPersistencePort historyPersistence;
    @Mock
    private OperativePortraitPort images;
    @Mock
    private ImageReferencePort references;
    private TitleImages titleImages;

    private ArbitrationFixtures.RecordingEvents events;
    private MissionService service;

    @BeforeEach
    void setUp() {
        events = ServiceFixtures.events(historyPersistence);
        titleImages = new TitleImages(images, references);
        service = new MissionService(persistence, CATALOG, new MissionPolicy(), events, CLOCK, titleImages, () -> Campaign.START);
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void requiresAllCollaborators() {
        MissionPolicy policy = new MissionPolicy();

        assertThatNullPointerException().isThrownBy(() -> new MissionService(
                null, CATALOG, policy, events, CLOCK, titleImages, () -> Campaign.START));
        assertThatNullPointerException().isThrownBy(() -> new MissionService(
                persistence, null, policy, events, CLOCK, titleImages, () -> Campaign.START));
        assertThatNullPointerException().isThrownBy(() -> new MissionService(
                persistence, CATALOG, null, events, CLOCK, titleImages, () -> Campaign.START));
        assertThatNullPointerException().isThrownBy(() -> new MissionService(
                persistence, CATALOG, policy, null, CLOCK, titleImages, () -> Campaign.START));
        assertThatNullPointerException().isThrownBy(() -> new MissionService(
                persistence, CATALOG, policy, events, null, titleImages, () -> Campaign.START));
        assertThatNullPointerException().isThrownBy(() -> new MissionService(
                persistence, CATALOG, policy, events, CLOCK, null, () -> Campaign.START));
    }

    // ---- reading ----

    @Test
    void publishedMissionsAreVisibleToEverybodyUnpublishedOnlyToManagers() {
        Mission published = stored(true, ALPHA);
        Mission draft = stored(false, ALPHA);
        known(published, draft);

        assertThat(service.findByIdForRequest(published.getId(), ALPHA, false, ANONYMOUS)).contains(published);
        assertThat(service.findByIdForRequest(published.getId(), null, false, PLAYER_A)).contains(published);
        assertThat(service.findByIdForRequest(draft.getId(), ALPHA, false, ANONYMOUS)).isEmpty();
        assertThat(service.findByIdForRequest(draft.getId(), ALPHA, false, COMMANDER)).isEmpty();
        assertThat(service.findByIdForRequest(draft.getId(), ALPHA, false, JUDGE)).contains(draft);
        assertThat(service.findByIdForRequest(draft.getId(), null, false, ORGA)).contains(draft);
    }

    @Test
    void aMissionIsOnlyVisibleInItsAssignedAndKnownFactions() {
        Mission alpha = stored(true, ALPHA);
        Mission gone = stored(true, UNKNOWN);
        known(alpha, gone);

        assertThat(service.findByIdForRequest(alpha.getId(), ALPHA, false, ADMIN)).contains(alpha);
        assertThat(service.findByIdForRequest(alpha.getId(), BETA, false, ADMIN)).isEmpty();
        assertThat(service.findByIdForRequest(gone.getId(), UNKNOWN, false, ADMIN)).isEmpty();
        assertThat(service.findByIdForRequest(gone.getId(), null, false, ADMIN)).contains(gone);
    }

    @Test
    void deletedMissionsAreShownOnRequestToManagersOnly() {
        Mission deleted = stored(true, ALPHA).delete(CLOCK);
        known(deleted);

        assertThat(service.findByIdForRequest(deleted.getId(), ALPHA, false, ORGA)).isEmpty();
        assertThat(service.findByIdForRequest(deleted.getId(), ALPHA, true, ORGA)).contains(deleted);
        assertThat(service.findByIdForRequest(deleted.getId(), ALPHA, true, JUDGE)).contains(deleted);
        assertThatThrownBy(() -> service.findByIdForRequest(deleted.getId(), ALPHA, true, PLAYER_A))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.findByIdForRequest(deleted.getId(), ALPHA, true, COMMANDER))
                .isInstanceOf(OperativeAccessDeniedException.class);
    }

    @Test
    void searchShowsManagersAllMissionsAndOthersThePublishedOnes() {
        Page<Mission> page = new Page<>(List.of(stored(true, ALPHA)), 0, 20, 1);
        when(persistence.search(eq(ALPHA), any(), eq(true), eq(PAGE))).thenReturn(page);
        when(persistence.search(eq(ALPHA), any(), eq(false), eq(PAGE))).thenReturn(page);

        assertThat(service.search(ALPHA, MissionFilter.all(), PAGE, ANONYMOUS)).isSameAs(page);
        verify(persistence).search(ALPHA, MissionFilter.all(), true, PAGE);
        assertThat(service.search(ALPHA, new MissionFilter("syn", true), PAGE, JUDGE)).isSameAs(page);
        verify(persistence).search(ALPHA, new MissionFilter("syn", true), false, PAGE);
    }

    @Test
    void searchRejectsUnknownFactionsAndDeletedEntriesForOthers() {
        assertThatThrownBy(() -> service.search(UNKNOWN, MissionFilter.all(), PAGE, ORGA))
                .isInstanceOf(UnknownFactionException.class);
        assertThatThrownBy(() -> service.search(null, MissionFilter.all(), PAGE, ORGA))
                .isInstanceOf(UnknownFactionException.class);
        assertThatThrownBy(() -> service.search(ALPHA, new MissionFilter(null, true), PAGE, PLAYER_A))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verify(persistence, never()).search(any(), any(), org.mockito.ArgumentMatchers.anyBoolean(), any());
    }

    @Test
    void aNewMissionStartsNowWithTheDefaultPeriod() {
        Mission withFaction = service.newMission(ALPHA);
        Mission without = service.newMission(null);

        assertThat(withFaction.getStart()).isEqualTo(NOW);
        assertThat(withFaction.getPeriod()).isEqualTo(Mission.DEFAULT_PERIOD);
        assertThat(withFaction.getFactions()).containsExactly(ALPHA);
        assertThat(without.getFactions()).isEmpty();
        assertThat(without.getId()).isNull();
    }

    // ---- create ----

    @Test
    void orgaCreatesMissionsWithTheDefaultEntry() {
        Mission submitted = valid().toBuilder().id(UUID.randomUUID()).deleted(EARLIER).faction(ALPHA).build();

        Mission created = service.create(submitted, null, ORGA);

        assertThat(created.getId()).isNotNull().isNotEqualTo(submitted.getId());
        assertThat(created.getCreated()).isEqualTo(NOW);
        assertThat(created.isDeleted()).isFalse();
        HistoryEntry entry = savedEntry();
        assertThat(entry.getOwnerType()).isEqualTo(HistoryOwnerType.MISSION);
        assertThat(entry.getOwnerId()).isEqualTo(created.getId());
        assertThat(entry.getCreator()).isEqualTo(ServiceFixtures.ORGA_ID);
        assertThat(entry.getType()).isEqualTo(HistoryType.PUBLIC);
        assertThat(entry.getData()).isEqualTo("Created mission");
    }

    @Test
    void judgesCreateNoMissions() {
        Mission withFaction = valid().toBuilder().faction(ALPHA).build();

        assertThatThrownBy(() -> service.create(withFactionless(), null, JUDGE))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.create(withFaction, null, JUDGE))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verifyNoInteractions(persistence, historyPersistence);
    }

    @Test
    void aMissionNeedsAtLeastOneFaction() {
        assertThatThrownBy(() -> service.create(withFactionless(), null, ADMIN))
                .isInstanceOfSatisfying(InvalidMissionException.class, exception ->
                        assertThat(exception.violationCodes()).extracting(Violation::field, Violation::code)
                                .containsExactly(tuple("factions", Violation.REQUIRED)));
        verify(persistence, never()).save(any());
    }

    @Test
    void adminAndOrgaCreateMissionsWithTheTextOfTheUser() {
        Mission withFactions = valid().toBuilder().faction(ALPHA).build();

        Mission created = service.create(withFactions, " Planned for tests. ", ORGA);

        assertThat(created.getFactions()).containsExactly(ALPHA);
        assertThat(savedEntry().getData()).isEqualTo("Planned for tests.");
        assertThat(savedEntry().getCreator()).isEqualTo(ServiceFixtures.ORGA_ID);
    }

    @Test
    void commandersPlayersAndAnonymousCallersCreateNoMissions() {
        for (OperativeCaller caller : List.of(COMMANDER, PLAYER_A, ANONYMOUS)) {
            assertThatThrownBy(() -> service.create(valid(), null, caller))
                    .as(caller.name()).isInstanceOf(OperativeAccessDeniedException.class);
        }
        verifyNoInteractions(persistence, historyPersistence);
    }

    @Test
    void createRejectsInvalidDataUnknownFactionsAndLongEntries() {
        Mission invalid = valid().toBuilder().name(" ").faction("syn-zeta").faction("syn-gamma").faction(ALPHA).build();

        assertThatThrownBy(() -> service.create(invalid, ServiceFixtures.tooLongEntry(), ADMIN))
                .isInstanceOfSatisfying(InvalidMissionException.class, exception -> {
                    assertThat(exception.violationCodes()).extracting(Violation::field, Violation::code)
                            .containsExactly(tuple("name", Violation.REQUIRED),
                                    tuple("factions", Violation.UNKNOWN_FACTION),
                                    tuple("factions", Violation.UNKNOWN_FACTION),
                                    tuple("historyEntry", Violation.LENGTH));
                    assertThat(exception.violationCodes().get(1).args()).containsExactly("syn-gamma");
                    assertThat(exception.violationCodes().get(2).args()).containsExactly("syn-zeta");
                    assertThat(exception.getViolations()).hasSize(4);
                });
        verify(persistence, never()).save(any());
    }

    // ---- update ----

    @Test
    void updateChangesTheDetailsAndKeepsTheFactions() {
        Mission stored = stored(true, ALPHA);
        known(stored);
        Mission changes = valid().toBuilder().name("SYN Renamed").version(stored.getVersion()).faction(ALPHA).build();

        Mission updated = service.update(ALPHA, stored.getId(), changes, null, null, JUDGE);

        assertThat(updated.getId()).isEqualTo(stored.getId());
        assertThat(updated.getName()).isEqualTo("SYN Renamed");
        assertThat(updated.getFactions()).containsExactly(ALPHA);
        assertThat(updated.getModified()).isEqualTo(NOW);
        assertThat(savedEntry().getData()).isEqualTo("Modified mission");
        assertThat(savedEntry().getOwnerId()).isEqualTo(stored.getId());
    }

    @Test
    void updateWithoutVersionChangesTheMission() {
        Mission stored = stored(true, ALPHA);
        known(stored);
        Mission changes = valid().toBuilder().name("SYN Unversioned").faction(ALPHA).build();

        assertThat(service.update(null, stored.getId(), changes, null, "Text of the editor.", ORGA).getName())
                .isEqualTo("SYN Unversioned");
        assertThat(savedEntry().getData()).isEqualTo("Text of the editor.");
    }

    @Test
    void judgesChangeTheDataAndTheFactionsOfAMission() {
        Mission stored = stored(true, ALPHA);
        known(stored);
        Mission changes = valid().toBuilder().name("SYN Judged").published(false).faction(BETA).build();

        Mission updated = service.update(ALPHA, stored.getId(), changes, null, null, JUDGE);

        assertThat(updated.getName()).isEqualTo("SYN Judged");
        assertThat(updated.isPublished()).isFalse();
        assertThat(updated.getFactions()).containsExactly(BETA);
        assertThat(savedEntry().getCreator()).isEqualTo(ServiceFixtures.JUDGE_ID);
    }

    @Test
    void noManagerRemovesTheLastFaction() {
        Mission stored = stored(true, ALPHA);
        known(stored);
        Mission emptied = valid().toBuilder().version(stored.getVersion()).build();

        for (OperativeCaller caller : List.of(ORGA, JUDGE, ADMIN)) {
            assertThatThrownBy(() -> service.update(ALPHA, stored.getId(), emptied, null, null, caller))
                    .as(caller.name())
                    .isInstanceOfSatisfying(InvalidMissionException.class, exception ->
                            assertThat(exception.violationCodes()).extracting(Violation::field, Violation::code)
                                    .containsExactly(tuple("factions", Violation.REQUIRED)));
        }
        verify(persistence, never()).save(any());
    }

    @Test
    void managersAddFactionsByUpdate() {
        Mission stored = stored(true, ALPHA);
        known(stored);
        Mission changes = valid().toBuilder().faction(ALPHA).faction(BETA).build();

        assertThat(service.update(ALPHA, stored.getId(), changes, null, null, ADMIN).getFactions())
                .containsExactlyInAnyOrder(ALPHA, BETA);
    }

    /** The version of the change has no effect: the last save wins. */
    @Test
    void theLastSaveWins() {
        Mission stored = stored(true, ALPHA);
        known(stored);
        Mission changes = valid().toBuilder().version(stored.getVersion() + 1).name("SYN Later").faction(ALPHA).build();

        assertThat(service.update(ALPHA, stored.getId(), changes, new MissionShown(true, Set.of(ALPHA)), null, ORGA)
                .getName()).isEqualTo("SYN Later");
    }

    /** Nobody publishes a text for a mission that the form showed as unpublished, and nobody publishes one again. */
    @Test
    void aFormThatShowedAnotherPublicationStateIsRefused() {
        for (boolean published : new boolean[] {true, false}) {
            Mission stored = stored(published, ALPHA);
            known(stored);
            Mission changes = valid().toBuilder().published(!published).faction(ALPHA).build();

            assertThatThrownBy(() -> service.update(ALPHA, stored.getId(), changes,
                    new MissionShown(!published, Set.of(ALPHA)), null, ORGA))
                    .isInstanceOfSatisfying(ConcurrentChangeException.class, exception -> {
                        assertThat(exception.getType()).isEqualTo(HistoryOwnerType.MISSION);
                        assertThat(exception.getId()).isEqualTo(stored.getId());
                    });
        }
        verify(persistence, never()).save(any());
    }

    @Test
    void aFormDoesNotBringBackAFactionThatSomebodyElseRemoved() {
        Mission stored = stored(true, ALPHA);
        known(stored);

        assertThat(service.update(ALPHA, stored.getId(), valid().toBuilder().faction(ALPHA).faction(BETA).build(),
                new MissionShown(true, Set.of(ALPHA, BETA)), null, ORGA).getFactions()).containsExactly(ALPHA);
    }

    @Test
    void updateOfMissingForeignOrDeletedMissionsIsNotFound() {
        Mission alpha = stored(true, ALPHA);
        Mission deleted = stored(true, ALPHA).delete(CLOCK);
        UUID unknown = UUID.randomUUID();
        known(alpha, deleted);
        when(persistence.findById(unknown)).thenReturn(Optional.empty());
        Mission changes = valid().toBuilder().faction(ALPHA).build();

        assertThatThrownBy(() -> service.update(BETA, alpha.getId(), changes, null, null, ORGA))
                .isInstanceOf(MissionNotFoundException.class);
        assertThatThrownBy(() -> service.update(ALPHA, deleted.getId(), changes, null, null, ORGA))
                .isInstanceOf(MissionNotFoundException.class);
        assertThatThrownBy(() -> service.update(ALPHA, unknown, changes, null, null, ORGA))
                .isInstanceOf(MissionNotFoundException.class).hasMessageContaining(unknown.toString());
        verify(persistence, never()).save(any());
    }

    @Test
    void updateIsDeniedToNonManagersAndRejectsInvalidData() {
        Mission stored = stored(true, ALPHA);
        known(stored);
        Mission invalid = valid().toBuilder().start(null).faction(ALPHA).build();

        assertThatThrownBy(() -> service.update(ALPHA, stored.getId(), invalid, null, null, COMMANDER))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.update(ALPHA, stored.getId(), invalid, null, null, ORGA))
                .isInstanceOfSatisfying(InvalidMissionException.class, exception ->
                        assertThat(exception.violationCodes()).extracting(Violation::field).containsExactly("start"));
        verify(persistence, never()).save(any());
    }

    // ---- assign factions ----

    @Test
    void managersAddFactionsToAMission() {
        Mission stored = stored(true, ALPHA);
        known(stored);

        Mission assigned = service.assignFactions(ALPHA, stored.getId(), Set.of(BETA), JUDGE);

        assertThat(assigned.getFactions()).containsExactlyInAnyOrder(ALPHA, BETA);
        assertThat(savedEntry().getData()).isEqualTo("Modified mission");
        assertThat(savedEntry().getCreator()).isEqualTo(ServiceFixtures.JUDGE_ID);
    }

    @Test
    void assigningFactionsIsDeniedToNonManagersAndRejectsUnknownFactions() {
        Mission stored = stored(true, ALPHA);
        known(stored);

        for (OperativeCaller caller : List.of(COMMANDER, PLAYER_A, ANONYMOUS)) {
            assertThatThrownBy(() -> service.assignFactions(ALPHA, stored.getId(), Set.of(BETA), caller))
                    .as(caller.name()).isInstanceOf(OperativeAccessDeniedException.class);
        }
        assertThatThrownBy(() -> service.assignFactions(ALPHA, stored.getId(), Set.of(UNKNOWN), ADMIN))
                .isInstanceOfSatisfying(InvalidMissionException.class, exception ->
                        assertThat(exception.violationCodes()).extracting(Violation::code)
                                .containsExactly(Violation.UNKNOWN_FACTION));
        assertThatThrownBy(() -> service.assignFactions(BETA, stored.getId(), Set.of(BETA), ADMIN))
                .isInstanceOf(MissionNotFoundException.class);
        verify(persistence, never()).save(any());
    }

    // ---- delete and restore ----

    @Test
    void deleteSoftDeletesTheMissionAndWritesTheEntry() {
        Mission stored = stored(true, ALPHA);
        known(stored);

        service.delete(ALPHA, stored.getId(), ORGA);

        ArgumentCaptor<Mission> mission = ArgumentCaptor.forClass(Mission.class);
        ArgumentCaptor<HistoryEntry> entry = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence).save(mission.capture());
        verify(historyPersistence).append(entry.capture());
        assertThat(mission.getValue().getDeleted()).isEqualTo(NOW);
        assertThat(entry.getValue().getData()).isEqualTo("Deleted mission");
        assertThat(entry.getValue().getOwnerId()).isEqualTo(stored.getId());
        assertThat(entry.getValue().getCreator()).isEqualTo(ServiceFixtures.ORGA_ID);
    }

    @Test
    void deleteOfMissingOrDeletedMissionsDoesNothing() {
        Mission deleted = stored(true, ALPHA).delete(CLOCK);
        UUID unknown = UUID.randomUUID();
        known(deleted);
        when(persistence.findById(unknown)).thenReturn(Optional.empty());

        service.delete(ALPHA, deleted.getId(), ORGA);
        service.delete(ALPHA, unknown, ORGA);

        verify(persistence, never()).save(any());
        assertThatThrownBy(() -> service.delete(ALPHA, deleted.getId(), PLAYER_A))
                .isInstanceOf(OperativeAccessDeniedException.class);
    }

    @Test
    void restoreBringsBackADeletedMission() {
        Mission deleted = stored(true, ALPHA).delete(CLOCK);
        Mission active = stored(true, ALPHA);
        known(deleted, active);

        Mission restored = service.restore(ALPHA, deleted.getId(), ADMIN);

        assertThat(restored.isDeleted()).isFalse();
        assertThat(savedEntry().getData()).isEqualTo("Restored mission");
        assertThat(service.restore(ALPHA, active.getId(), ADMIN)).isSameAs(active);
        verify(persistence).save(any());
    }

    @Test
    void restoreIsDeniedToNonManagersAndNotFoundForMissingMissions() {
        Mission deleted = stored(true, ALPHA).delete(CLOCK);
        known(deleted);

        assertThatThrownBy(() -> service.restore(ALPHA, deleted.getId(), COMMANDER))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.restore(BETA, deleted.getId(), ORGA))
                .isInstanceOf(MissionNotFoundException.class);
        verify(persistence, never()).save(any());
    }

    // ---- helpers ----

    // ---- selectable missions and title image ----

    @Test
    void aBriefingChoosesTheMissionsThatHaveNotEndedAtItsDateFromAllPages() {
        // The default period is three months: a mission that starts four months before the date has ended.
        Mission running = stored(true, ALPHA);
        Mission ended = stored(true, ALPHA).toBuilder().start(NOW.minusMonths(4)).build();
        List<Mission> firstPage = java.util.Collections.nCopies(SelectableEntries.PAGE_SIZE, ended);
        when(persistence.search(eq(ALPHA), eq(MissionFilter.all()), eq(true), eq(new PageRequest(0, 100))))
                .thenReturn(new Page<>(firstPage, 0, 100, 101));
        when(persistence.search(eq(ALPHA), eq(MissionFilter.all()), eq(true), eq(new PageRequest(1, 100))))
                .thenReturn(new Page<>(List.of(running), 1, 100, 101));

        assertThat(service.selectableForBriefing(ALPHA, null, COMMANDER)).containsExactly(running);
        assertThat(service.selectableForBriefing(ALPHA, NOW.minusMonths(2), COMMANDER)).hasSize(101);
    }

    @Test
    void theSelectableMissionsNeedAKnownFaction() {
        assertThatThrownBy(() -> service.selectableForBriefing(UNKNOWN, NOW, COMMANDER))
                .isInstanceOf(UnknownFactionException.class);
    }

    @Test
    void aReplacedTitleImageDeletesTheOldUploadOnBehalfOfTheEditor() {
        String upload = "/images/00000000-0000-4000-8000-0000000000c2";
        Mission stored = stored(true, ALPHA).toBuilder().imageUrl(upload).build();
        known(stored);

        Mission updated = service.update(ALPHA, stored.getId(), valid().toBuilder().faction(ALPHA).build(), null, null,
                ORGA);

        assertThat(updated.getImageUrl()).isNull();
        verify(images).delete(upload, ORGA.profileId());
    }

    @Test
    void anUnchangedTitleImageDeletesNothingAndAnInvalidOneIsRejected() {
        String upload = "/images/00000000-0000-4000-8000-0000000000c2";
        Mission stored = stored(true, ALPHA).toBuilder().imageUrl(upload).build();
        known(stored);

        service.update(ALPHA, stored.getId(), valid().toBuilder().faction(ALPHA).imageUrl(upload).build(), null, null, ORGA);
        assertThatThrownBy(() -> service.update(ALPHA, stored.getId(), valid().toBuilder().faction(ALPHA)
                .imageUrl("ftp://images.example.invalid/a.png").build(), null, null, ORGA))
                .isInstanceOf(InvalidMissionException.class);

        verify(images, never()).delete(any(), any());
    }

    @Test
    void aMissionAttachesOnlyAnUploadOfTheCallerAndKeepsAnImageThatAnotherObjectUses() {
        String own = "/images/00000000-0000-4000-8000-0000000000ca";
        String foreign = "/images/00000000-0000-4000-8000-0000000000cb";
        when(images.isUploadedBy(own, ORGA.profileId())).thenReturn(true);
        when(references.isReferenced(own)).thenReturn(true);
        Mission stored = stored(true, ALPHA);
        known(stored);

        assertThatThrownBy(() -> service.update(ALPHA, stored.getId(), valid().toBuilder().faction(ALPHA)
                .imageUrl(foreign).build(), null, null, ORGA)).isInstanceOfSatisfying(InvalidMissionException.class,
                invalid -> assertThat(invalid.violationCodes()).extracting(Violation::code)
                        .containsExactly(Violation.IMAGE_FOREIGN));
        assertThatThrownBy(() -> service.create(valid().toBuilder().faction(ALPHA).imageUrl(foreign).build(), null,
                ORGA)).isInstanceOf(InvalidMissionException.class);
        Mission attached = service.update(ALPHA, stored.getId(), valid().toBuilder().faction(ALPHA).imageUrl(own)
                .build(), null, null, ORGA);
        known(attached);
        service.update(ALPHA, attached.getId(), valid().toBuilder().faction(ALPHA).build(), null, null, ORGA);

        assertThat(attached.getImageUrl()).isEqualTo(own);
        verify(images, never()).delete(any(), any());
    }

    @Test
    void anotherSpellingOfAnImageInUseIsTheSameImageAndIsNeverDeletedThroughAMission() {
        String own = "/images/0000000a-000b-400c-800d-0000000000ca";
        when(images.isUploadedBy(own, ORGA.profileId())).thenReturn(true);
        when(references.isReferenced(own)).thenReturn(true);
        Mission stored = stored(true, ALPHA);
        known(stored);

        Mission attached = service.update(ALPHA, stored.getId(), valid().toBuilder().faction(ALPHA)
                .imageUrl("/images/0000000A-000B-400C-800D-0000000000CA").build(), null, null, ORGA);
        known(attached);
        service.update(ALPHA, attached.getId(), valid().toBuilder().faction(ALPHA).build(), null, null, ORGA);

        assertThat(attached.getImageUrl()).isEqualTo(own);
        verify(images, never()).delete(any(), any());
    }

    // ---- domain events (ADR-053): no use case skips its event ----

    @Test
    void createPublishesACreatedEventWithTheEntryOfTheMission() {
        Mission created = service.create(valid().toBuilder().faction(ALPHA).build(), " SYN text ", ORGA);

        MissionEvent event = EventAsserts.assertEvent(events.single(MissionEvent.class), DcisChange.CREATED,
                ServiceFixtures.ORGA_ID, " SYN text ", HistoryEntries.change(HistoryOwner.of(created),
                        HistoryAction.CREATED));
        assertThat(event.mission()).isEqualTo(created);
        assertThat(savedEntry().getData()).isEqualTo("SYN text");
    }

    @Test
    void updatePublishesAnUpdatedEvent() {
        Mission stored = stored(true, ALPHA);
        known(stored);

        Mission updated = service.update(ALPHA, stored.getId(),
                valid().toBuilder().name("SYN Renamed").faction(ALPHA).build(), null, null, JUDGE);

        MissionEvent event = EventAsserts.assertEvent(events.single(MissionEvent.class), DcisChange.UPDATED,
                ServiceFixtures.JUDGE_ID, null, HistoryEntries.change(HistoryOwner.of(updated),
                        HistoryAction.MODIFIED));
        assertThat(event.mission()).isEqualTo(updated);
        assertThat(savedEntry().getData()).isEqualTo("Modified mission");
    }

    @Test
    void anUpdateThatPublishesTheMissionPublishesAPublishedEventOnlyOnce() {
        Mission unpublished = stored(false, ALPHA);
        known(unpublished);

        Mission published = service.update(ALPHA, unpublished.getId(),
                valid().toBuilder().published(true).faction(ALPHA).build(), null, null, ORGA);
        known(published);
        service.update(ALPHA, unpublished.getId(),
                valid().toBuilder().published(true).name("SYN again").faction(ALPHA).build(), null, null, ORGA);

        assertThat(events.history(MissionEvent.class)).extracting(MissionEvent::change)
                .containsExactly(DcisChange.PUBLISHED, DcisChange.UPDATED);
        EventAsserts.assertEvent(events.history(MissionEvent.class).getFirst(), DcisChange.PUBLISHED,
                ServiceFixtures.ORGA_ID, null, HistoryEntries.change(HistoryOwner.of(published),
                        HistoryAction.MODIFIED));
    }

    @Test
    void assignFactionsPublishesAnUpdatedEvent() {
        Mission stored = stored(true, ALPHA);
        known(stored);

        Mission assigned = service.assignFactions(ALPHA, stored.getId(), Set.of(BETA), JUDGE);

        MissionEvent event = EventAsserts.assertEvent(events.single(MissionEvent.class), DcisChange.UPDATED,
                ServiceFixtures.JUDGE_ID, null, HistoryEntries.change(HistoryOwner.of(assigned),
                        HistoryAction.MODIFIED));
        assertThat(event.mission().getFactions()).containsExactlyInAnyOrder(ALPHA, BETA);
    }

    @Test
    void deletePublishesADeletedEventAndRestorePublishesAnUpdatedEvent() {
        Mission stored = stored(true, ALPHA);
        known(stored);

        service.delete(ALPHA, stored.getId(), ORGA);

        MissionEvent deleted = EventAsserts.assertEvent(events.single(MissionEvent.class), DcisChange.DELETED,
                ServiceFixtures.ORGA_ID, null, HistoryEntries.change(HistoryOwner.of(stored), HistoryAction.DELETED));
        assertThat(deleted.mission().isDeleted()).isTrue();

        known(deleted.mission());
        service.restore(ALPHA, stored.getId(), ADMIN);

        assertThat(events.history(MissionEvent.class)).hasSize(2);
        MissionEvent restored = EventAsserts.assertEvent(events.history(MissionEvent.class).getLast(),
                DcisChange.UPDATED, ServiceFixtures.ADMIN_ID, null,
                HistoryEntries.change(HistoryOwner.of(stored), HistoryAction.RESTORED));
        assertThat(restored.mission().isDeleted()).isFalse();
    }

    @Test
    void useCasesThatChangeNothingPublishNoEvent() {
        Mission deleted = stored(true, ALPHA).delete(CLOCK);
        Mission active = stored(true, ALPHA);
        known(deleted, active);

        service.delete(ALPHA, deleted.getId(), ORGA);
        service.restore(ALPHA, active.getId(), ORGA);

        assertThat(events.all).isEmpty();
    }

    private void known(final Mission... missions) {
        for (Mission mission : missions) {
            when(persistence.findById(mission.getId())).thenReturn(Optional.of(mission));
        }
    }

    private HistoryEntry savedEntry() {
        ArgumentCaptor<HistoryEntry> entry = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence).save(any());
        verify(historyPersistence).append(entry.capture());
        return entry.getValue();
    }

    private static Mission withFactionless() {
        return valid();
    }

    private static Mission valid() {
        return Mission.builder()
                .name("SYN Mission")
                .description("Synthetic mission.")
                .successCriteria("SYN success")
                .goodSuccessCriteria("SYN good success")
                .outstandingSuccessCriteria("SYN outstanding success")
                .start(NOW)
                .build();
    }

    private static Mission stored(final boolean published, final String faction) {
        return valid().toBuilder()
                .id(UUID.randomUUID())
                .version(3)
                .created(EARLIER)
                .modified(EARLIER)
                .published(published)
                .faction(faction)
                .build();
    }

    /** The CED of the campaign is the preset; a change without a CED keeps the stored one (ADR-062). */
    @Test
    void aMissionWithoutACedGetsThatOfTheCampaign() {
        LocalDate day = LocalDate.of(2018, 3, 10);

        assertThat(service.newMission(ALPHA).getCed()).isEqualTo(Campaign.START);
        assertThat(service.create(stored(true, ALPHA), null, ORGA).getCed()).isEqualTo(Campaign.START);
        assertThat(service.create(stored(true, ALPHA).withCedOr(day), null, ORGA).getCed()).isEqualTo(day);

        Mission known = stored(true, ALPHA).withCedOr(day);
        known(known);
        assertThat(service.update(ALPHA, known.getId(), known.toBuilder().ced(null).build(), null, null, ORGA).getCed())
                .isEqualTo(day);
    }
}
