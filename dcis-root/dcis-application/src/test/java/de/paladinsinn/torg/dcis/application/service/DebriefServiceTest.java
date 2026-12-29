/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.BriefingNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.DebriefExistsException;
import de.paladinsinn.torg.dcis.application.port.in.DebriefFilter;
import de.paladinsinn.torg.dcis.application.port.in.DebriefNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidDebriefException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException;
import de.paladinsinn.torg.dcis.application.port.out.BriefingPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.DebriefPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Campaign;
import de.paladinsinn.torg.dcis.domain.model.Debrief;
import de.paladinsinn.torg.dcis.domain.model.DebriefPolicy;
import de.paladinsinn.torg.dcis.domain.model.OutcomeLevel;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeDebrief;
import de.paladinsinn.torg.dcis.domain.model.OperativeParticipant;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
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
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import de.paladinsinn.torg.dcis.domain.event.DebriefEvent;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;

import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ADMIN;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ADMIN_ID;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.COMMANDER_ID;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.JUDGE_ID;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ORGA_ID;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.PLAYER_A_ID;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.PLAYER_B_ID;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ALPHA;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ANONYMOUS;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.BETA;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.CATALOG;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.CLOCK;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.COMMANDER;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.EARLIER;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.JUDGE;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.LATER;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.NOW;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ORGA;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.OTHER_COMMANDER;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.PLAYER_A;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.PLAYER_B;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.UNKNOWN;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.operative;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Roles, tenants (ADR-043), the participant rule, and history entries (ADR-053) of the debrief use cases.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DebriefServiceTest {
    private static final PageRequest PAGE = new PageRequest(0, 20);
    private static final UUID PLAYER_C_ID = UUID.fromString("00000000-0000-4000-8000-000000000b03");
    private static final OperativeCaller PLAYER_C = new OperativeCaller("test-player-c", Set.of("PLAYER"), PLAYER_C_ID);

    @Mock
    private DebriefPersistencePort persistence;
    @Mock
    private BriefingPersistencePort briefings;
    @Mock
    private OperativePersistencePort operatives;
    @Mock
    private HistoryPersistencePort historyPersistence;

    private final Map<UUID, Briefing> briefingStore = new HashMap<>();
    private final Map<UUID, Debrief> debriefStore = new HashMap<>();
    private final Map<UUID, Operative> operativeStore = new HashMap<>();

    private ArbitrationFixtures.RecordingEvents events;
    private DebriefService service;

    private Operative opA;
    private Operative opB;
    private Operative opC;
    private Briefing briefing;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        events = ServiceFixtures.events(historyPersistence);
        service = new DebriefService(persistence, briefings, operatives, CATALOG, new DebriefPolicy(), events, CLOCK, () -> Campaign.START);
        when(persistence.findById(any())).thenAnswer(call -> Optional.ofNullable(debriefStore.get(call.getArgument(0))));
        when(persistence.findByBriefing(any())).thenAnswer(call -> debriefStore.values().stream()
                .filter(debrief -> debrief.getBriefing().equals(call.getArgument(0))).findFirst());
        when(persistence.save(any())).thenAnswer(call -> call.getArgument(0));
        when(briefings.findById(any())).thenAnswer(call -> Optional.ofNullable(briefingStore.get(call.getArgument(0))));
        when(operatives.findByIds(any())).thenAnswer(call -> ((Collection<UUID>) call.getArgument(0)).stream()
                .map(operativeStore::get).filter(Objects::nonNull).toList());

        opA = known(operative(PLAYER_A_ID, ALPHA));
        opB = known(operative(PLAYER_B_ID, ALPHA));
        opC = known(operative(PLAYER_C_ID, BETA));
        briefing = stored(briefing(OperativeParticipant.builder().operative(opA.getId())
                        .status(ParticipationStatus.CONFIRMED).build(),
                OperativeParticipant.tentative(opB.getId())));
    }

    @Test
    void requiresAllCollaborators() {
        DebriefPolicy policy = new DebriefPolicy();

        assertThatNullPointerException().isThrownBy(() -> new DebriefService(
                null, briefings, operatives, CATALOG, policy, events, CLOCK, () -> Campaign.START));
        assertThatNullPointerException().isThrownBy(() -> new DebriefService(
                persistence, null, operatives, CATALOG, policy, events, CLOCK, () -> Campaign.START));
        assertThatNullPointerException().isThrownBy(() -> new DebriefService(
                persistence, briefings, null, CATALOG, policy, events, CLOCK, () -> Campaign.START));
        assertThatNullPointerException().isThrownBy(() -> new DebriefService(
                persistence, briefings, operatives, null, policy, events, CLOCK, () -> Campaign.START));
        assertThatNullPointerException().isThrownBy(() -> new DebriefService(
                persistence, briefings, operatives, CATALOG, null, events, CLOCK, () -> Campaign.START));
        assertThatNullPointerException().isThrownBy(() -> new DebriefService(
                persistence, briefings, operatives, CATALOG, policy, null, CLOCK, () -> Campaign.START));
        assertThatNullPointerException().isThrownBy(() -> new DebriefService(
                persistence, briefings, operatives, CATALOG, policy, events, null, () -> Campaign.START));
    }

    // ---- reading ----

    @Test
    void theDebriefIsVisibleToEditorsAndHandlersOfOperativesThatTookPart() {
        Debrief debrief = stored(debrief(briefing, entry(opA), entry(opC)));

        assertThat(service.findByIdForRequest(debrief.getId(), ALPHA, false, COMMANDER)).contains(debrief);
        assertThat(service.findByIdForRequest(debrief.getId(), ALPHA, false, JUDGE)).contains(debrief);
        assertThat(service.findByIdForRequest(debrief.getId(), ALPHA, false, PLAYER_A)).get()
                .extracting(found -> found.getTeam().stream().map(OperativeDebrief::getOperative).toList())
                .isEqualTo(List.of(opA.getId()));
        assertThat(service.findByIdForRequest(debrief.getId(), ALPHA, false, PLAYER_C)).isEmpty();
        assertThat(service.findByIdForRequest(debrief.getId(), ALPHA, false, PLAYER_B)).isEmpty();
        assertThat(service.findByIdForRequest(debrief.getId(), ALPHA, false, OTHER_COMMANDER)).isEmpty();
        assertThat(service.findByIdForRequest(debrief.getId(), ALPHA, false, ANONYMOUS)).isEmpty();
    }

    @Test
    void onlyAConfirmedRegistrationLetsTheHandlerReadTheDebrief() {
        Briefing declined = stored(briefing(OperativeParticipant.builder().operative(opC.getId())
                .status(ParticipationStatus.DECLINED).build()));
        Briefing confirmed = stored(briefing(OperativeParticipant.builder().operative(opC.getId())
                .status(ParticipationStatus.CONFIRMED).build()));
        Debrief ofDeclined = stored(debrief(declined, entry(opC)));
        Debrief ofConfirmed = stored(debrief(confirmed, entry(opC)));

        assertThat(service.findByIdForRequest(ofDeclined.getId(), ALPHA, false, PLAYER_C)).isEmpty();
        assertThat(service.findByBriefing(declined.getId(), ALPHA, PLAYER_C)).isEmpty();
        assertThat(service.findByIdForRequest(ofConfirmed.getId(), ALPHA, false, PLAYER_C)).contains(ofConfirmed);
        assertThat(service.findByBriefing(confirmed.getId(), ALPHA, PLAYER_C)).contains(ofConfirmed);
    }

    @Test
    void aDebriefWithoutOperativesIsVisibleToEditorsOnly() {
        Briefing empty = stored(briefing());
        Debrief debrief = stored(debrief(empty));

        assertThat(service.findByIdForRequest(debrief.getId(), null, false, PLAYER_A)).isEmpty();
        assertThat(service.findByIdForRequest(debrief.getId(), null, false, COMMANDER)).contains(debrief);
        verify(operatives, never()).findByIds(any());
    }

    @Test
    void debriefsOfAnotherFactionUnknownFactionsOrMissingBriefingsAreNotFound() {
        Debrief debrief = stored(debrief(briefing, entry(opA)));
        Briefing lost = stored(briefing().toBuilder().faction(UNKNOWN).build());
        Debrief ofLost = stored(debrief(lost));
        Debrief orphan = stored(debrief(briefing().toBuilder().id(UUID.randomUUID()).build()));

        assertThat(service.findByIdForRequest(debrief.getId(), BETA, false, ADMIN)).isEmpty();
        assertThat(service.findByIdForRequest(debrief.getId(), null, false, ADMIN)).contains(debrief);
        assertThat(service.findByIdForRequest(ofLost.getId(), null, false, ADMIN)).isEmpty();
        assertThat(service.findByIdForRequest(orphan.getId(), null, false, ADMIN)).isEmpty();
        assertThat(service.findByIdForRequest(UUID.randomUUID(), null, false, ADMIN)).isEmpty();
    }

    @Test
    void deletedDebriefsAreShownOnRequestToManagersOnly() {
        Debrief deleted = stored(debrief(briefing, entry(opA)).delete(CLOCK));

        assertThat(service.findByIdForRequest(deleted.getId(), ALPHA, false, ORGA)).isEmpty();
        assertThat(service.findByIdForRequest(deleted.getId(), ALPHA, true, ORGA)).contains(deleted);
        assertThatThrownBy(() -> service.findByIdForRequest(deleted.getId(), ALPHA, true, COMMANDER))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThat(service.findByBriefing(briefing.getId(), ALPHA, ORGA)).isEmpty();
    }

    @Test
    void theDebriefOfABriefingIsFoundForItsReaders() {
        Debrief debrief = stored(debrief(briefing, entry(opA)));

        assertThat(service.findByBriefing(briefing.getId(), ALPHA, PLAYER_A)).contains(debrief);
        assertThat(service.findByBriefing(briefing.getId(), ALPHA, PLAYER_B)).isEmpty();
        assertThat(service.findByBriefing(UUID.randomUUID(), ALPHA, ADMIN)).isEmpty();
    }

    @Test
    void aHandlerReadsOnlyTheEntriesOfTheOwnOperatives() {
        Briefing both = stored(briefing(confirmed(opA), confirmed(opB)));
        Debrief debrief = stored(debrief(both, entry(opA), entry(opB)));

        assertThat(operativesOf(service.findByIdForRequest(debrief.getId(), ALPHA, false, PLAYER_A)))
                .containsExactly(opA.getId());
        assertThat(operativesOf(service.findByBriefing(both.getId(), ALPHA, PLAYER_B))).containsExactly(opB.getId());
    }

    @Test
    void aHandlerDoesNotReadTheRatingOfAnOwnOperativeWhoseRegistrationWasDeclined() {
        Operative second = known(operative(PLAYER_A_ID, ALPHA));
        Briefing briefing = stored(briefing(confirmed(opA), OperativeParticipant.builder().operative(second.getId())
                .status(ParticipationStatus.DECLINED).build()));
        Debrief debrief = stored(debrief(briefing, entry(opA), entry(second)));

        assertThat(operativesOf(service.findByIdForRequest(debrief.getId(), ALPHA, false, PLAYER_A)))
                .containsExactly(opA.getId());
        assertThat(operativesOf(service.findByBriefing(briefing.getId(), ALPHA, COMMANDER)))
                .as("the commander edits the debrief and keeps every entry").containsExactly(opA.getId(), second.getId());
    }

    @Test
    void theCommanderAndTheManagersReadAllEntries() {
        Briefing both = stored(briefing(confirmed(opA), confirmed(opB)));
        Debrief debrief = stored(debrief(both, entry(opA), entry(opB)));

        assertThat(service.findByIdForRequest(debrief.getId(), ALPHA, false, COMMANDER)).contains(debrief);
        assertThat(service.findByBriefing(both.getId(), ALPHA, ORGA)).contains(debrief);
    }

    @Test
    void aCommanderWhoAlsoHandlesAnOperativeReadsEveryEntryOnce() {
        Operative ofCommander = known(operative(COMMANDER_ID, ALPHA));
        Briefing both = stored(briefing(confirmed(opA), confirmed(ofCommander)));
        Debrief debrief = stored(debrief(both, entry(opA), entry(ofCommander)));

        assertThat(operativesOf(service.findByBriefing(both.getId(), ALPHA, COMMANDER)))
                .containsExactly(opA.getId(), ofCommander.getId());
        assertThat(service.findByIdForRequest(debrief.getId(), ALPHA, false, COMMANDER)).contains(debrief);
    }

    @Test
    void searchNeedsASignedInCallerAndAKnownFactionAndRestrictsNonManagers() {
        Page<Debrief> page = new Page<>(List.of(), 0, 20, 0);
        when(persistence.search(any(), any(), any(), any())).thenReturn(page);

        assertThatThrownBy(() -> service.search(ALPHA, DebriefFilter.all(), PAGE, ANONYMOUS))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.search(UNKNOWN, DebriefFilter.all(), PAGE, ORGA))
                .isInstanceOf(UnknownFactionException.class);
        assertThatThrownBy(() -> service.search(ALPHA, new DebriefFilter(null, true), PAGE, ANONYMOUS))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verify(persistence, never()).search(any(), any(), any(), any());

        assertThat(service.search(ALPHA, DebriefFilter.all(), PAGE, PLAYER_A)).isEqualTo(page);
        verify(persistence).search(ALPHA, DebriefFilter.all(), PLAYER_A_ID, PAGE);
        assertThat(service.search(ALPHA, new DebriefFilter(UUID.randomUUID(), true), PAGE, JUDGE)).isEqualTo(page);
        verify(persistence).search(org.mockito.ArgumentMatchers.eq(ALPHA), any(),
                org.mockito.ArgumentMatchers.isNull(), org.mockito.ArgumentMatchers.eq(PAGE));
    }

    @Test
    void theCommanderListsOwnDeletedDebriefsWithoutTeamAndDescriptionAndManagersInFull() {
        Debrief deleted = debrief(briefing, entry(opA)).delete(CLOCK);
        Debrief active = debrief(briefing, entry(opA));
        DebriefFilter filter = new DebriefFilter(null, true);
        Page<Debrief> page = new Page<>(List.of(deleted, active), 0, 20, 2);
        when(persistence.search(ALPHA, filter, COMMANDER_ID, PAGE)).thenReturn(page);
        when(persistence.search(ALPHA, filter, PLAYER_A_ID, PAGE)).thenReturn(page);
        when(persistence.search(ALPHA, filter, null, PAGE)).thenReturn(page);

        List<Debrief> own = service.search(ALPHA, filter, PAGE, COMMANDER).content();

        assertThat(own.getFirst().getTeam()).isEmpty();
        assertThat(own.getFirst().getDescription()).isNull();
        assertThat(own.getFirst().getSuccess()).isEqualTo(OutcomeLevel.SUCCESS);
        assertThat(own.getFirst().getBriefing()).isEqualTo(briefing.getId());
        assertThat(own.getFirst().getDeleted()).isEqualTo(NOW);
        assertThat(own.getLast().getTeam()).hasSize(1);
        assertThat(own.getLast().getDescription()).isEqualTo("SYN debrief");
        assertThat(service.search(ALPHA, filter, PAGE, PLAYER_A).content().getFirst().getTeam()).isEmpty();
        assertThat(service.search(ALPHA, filter, PAGE, JUDGE).content())
                .extracting(Debrief::getDescription).containsExactly("SYN debrief", "SYN debrief");
    }

    // ---- create ----

    @Test
    void theCommanderWritesTheDebriefOfTheBriefing() {
        Debrief submitted = debrief(briefing().toBuilder().id(UUID.randomUUID()).build(), entry(opA)).toBuilder()
                .deleted(EARLIER).build();

        Debrief created = service.create(ALPHA, briefing.getId(), submitted, null, COMMANDER);

        assertThat(created.getId()).isNotEqualTo(submitted.getId());
        assertThat(created.getBriefing()).isEqualTo(briefing.getId());
        assertThat(created.isDeleted()).isFalse();
        assertThat(created.getCreated()).isEqualTo(NOW);
        HistoryEntry entry = savedEntry();
        assertThat(entry.getOwnerType()).isEqualTo(HistoryOwnerType.DEBRIEF);
        assertThat(entry.getOwnerId()).isEqualTo(created.getId());
        assertThat(entry.getCreator()).isEqualTo(COMMANDER_ID);
        assertThat(entry.getData()).isEqualTo("Created debrief");
    }

    @Test
    void aBriefingHasOneDebriefOnly() {
        stored(debrief(briefing, entry(opA)).delete(CLOCK));

        assertThatThrownBy(() -> service.create(ALPHA, briefing.getId(), debrief(briefing, entry(opA)), null, ORGA))
                .isInstanceOf(DebriefExistsException.class).hasMessageContaining(briefing.getId().toString());
        verify(persistence, never()).save(any());
    }

    @Test
    void createNeedsAnActiveBriefingOfTheFactionAndItsEditor() {
        Briefing deleted = stored(briefing().delete(CLOCK));
        Debrief debrief = debrief(briefing, entry(opA));

        assertThatThrownBy(() -> service.create(ALPHA, deleted.getId(), debrief, null, COMMANDER))
                .isInstanceOf(BriefingNotFoundException.class);
        assertThatThrownBy(() -> service.create(BETA, briefing.getId(), debrief, null, COMMANDER))
                .isInstanceOf(BriefingNotFoundException.class);
        assertThatThrownBy(() -> service.create(ALPHA, UUID.randomUUID(), debrief, null, COMMANDER))
                .isInstanceOf(BriefingNotFoundException.class);
        assertThatThrownBy(() -> service.create(ALPHA, briefing.getId(), debrief, null, OTHER_COMMANDER))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.create(ALPHA, briefing.getId(), debrief, null, PLAYER_A))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verify(persistence, never()).save(any());
    }

    @Test
    void onlyConfirmedParticipantsAreDebriefed() {
        Debrief debrief = debrief(briefing, entry(opA), entry(opB), entry(opC),
                OperativeDebrief.builder().description("SYN text").success(OutcomeLevel.GOOD).build());

        assertThatThrownBy(() -> service.create(ALPHA, briefing.getId(), debrief, ServiceFixtures.tooLongEntry(),
                COMMANDER)).isInstanceOfSatisfying(InvalidDebriefException.class, exception ->
                assertThat(exception.violationCodes()).extracting(Violation::field, Violation::code)
                        .containsExactlyInAnyOrder(
                                tuple("team[null].operative", Violation.REQUIRED),
                                tuple("team[" + opB.getId() + "].operative", Violation.NOT_A_PARTICIPANT),
                                tuple("team[" + opC.getId() + "].operative", Violation.NOT_A_PARTICIPANT),
                                tuple("historyEntry", Violation.LENGTH)));
        verify(persistence, never()).save(any());
    }

    // ---- update ----

    @Test
    void theCommanderChangesTheDebrief() {
        Debrief stored = stored(debrief(briefing, entry(opA)));
        Debrief changes = Debrief.builder().version(stored.getVersion()).success(OutcomeLevel.OUTSTANDING)
                .description("SYN changed").build();

        Debrief updated = service.update(ALPHA, stored.getId(), changes, null, COMMANDER);

        assertThat(updated.getSuccess()).isEqualTo(OutcomeLevel.OUTSTANDING);
        assertThat(updated.getDescription()).isEqualTo("SYN changed");
        assertThat(updated.getTeam()).isEmpty();
        assertThat(updated.getBriefing()).isEqualTo(briefing.getId());
        assertThat(savedEntry().getData()).isEqualTo("Modified debrief");
    }

    @Test
    void managersChangeTheDebriefWithoutVersion() {
        Debrief stored = stored(debrief(briefing, entry(opA)));
        Debrief changes = debrief(briefing, entry(opA)).toBuilder().version(null).build();

        assertThat(service.update(null, stored.getId(), changes, "Corrected.", ADMIN).getId())
                .isEqualTo(stored.getId());
        assertThat(savedEntry().getData()).isEqualTo("Corrected.");
        assertThat(savedEntry().getCreator()).isEqualTo(ADMIN_ID);
    }

    /** The version of the change has no effect: the last save wins. */
    @Test
    void theLastSaveWins() {
        Debrief stored = stored(debrief(briefing, entry(opA)));
        Debrief outdated = debrief(briefing, entry(opA)).toBuilder().version(stored.getVersion() + 1)
                .description("SYN later").build();

        assertThat(service.update(ALPHA, stored.getId(), outdated, null, COMMANDER).getDescription())
                .isEqualTo("SYN later");
    }

    @Test
    void updateDetectsInvalidDataAndForeignEditors() {
        Debrief stored = stored(debrief(briefing, entry(opA)));
        Debrief outdated = debrief(briefing, entry(opA)).toBuilder().version(stored.getVersion() + 1).build();
        Debrief invalid = debrief(briefing, entry(opB)).toBuilder().version(stored.getVersion()).build();

        assertThatThrownBy(() -> service.update(ALPHA, stored.getId(), invalid, null, COMMANDER))
                .isInstanceOfSatisfying(InvalidDebriefException.class, exception ->
                        assertThat(exception.violationCodes()).extracting(Violation::code)
                                .containsExactly(Violation.NOT_A_PARTICIPANT));
        assertThatThrownBy(() -> service.update(ALPHA, stored.getId(), outdated, null, PLAYER_A))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verify(persistence, never()).save(any());
    }

    @Test
    void updateOfDeletedMissingOrForeignDebriefsIsNotFound() {
        Debrief deleted = stored(debrief(briefing, entry(opA)).delete(CLOCK));
        Debrief active = stored(debrief(stored(briefing()), entry(opA)));
        Debrief changes = debrief(briefing, entry(opA));

        assertThatThrownBy(() -> service.update(ALPHA, deleted.getId(), changes, null, ORGA))
                .isInstanceOf(DebriefNotFoundException.class).hasMessageContaining(deleted.getId().toString());
        assertThatThrownBy(() -> service.update(BETA, active.getId(), changes, null, ORGA))
                .isInstanceOf(DebriefNotFoundException.class);
        assertThatThrownBy(() -> service.update(ALPHA, UUID.randomUUID(), changes, null, ORGA))
                .isInstanceOf(DebriefNotFoundException.class);
        verify(persistence, never()).save(any());
    }

    // ---- delete and restore ----

    @Test
    void theCommanderDeletesAndAManagerRestoresTheDebrief() {
        Debrief active = stored(debrief(briefing, entry(opA)));

        service.delete(ALPHA, active.getId(), COMMANDER);

        ArgumentCaptor<Debrief> debrief = ArgumentCaptor.forClass(Debrief.class);
        ArgumentCaptor<HistoryEntry> entry = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence).save(debrief.capture());
        verify(historyPersistence).append(entry.capture());
        assertThat(debrief.getValue().getDeleted()).isEqualTo(NOW);
        assertThat(entry.getValue().getData()).isEqualTo("Deleted debrief");
        assertThat(entry.getValue().getOwnerType()).isEqualTo(HistoryOwnerType.DEBRIEF);

        stored(debrief.getValue());
        Debrief restored = service.restore(ALPHA, active.getId(), JUDGE);
        assertThat(restored.isDeleted()).isFalse();
        ArgumentCaptor<HistoryEntry> entries = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence, org.mockito.Mockito.times(2)).save(any());
        verify(historyPersistence, org.mockito.Mockito.times(2)).append(entries.capture());
        assertThat(entries.getAllValues().getLast().getData()).isEqualTo("Restored debrief");
        assertThat(entries.getAllValues().getLast().getCreator()).isEqualTo(JUDGE_ID);
    }

    @Test
    void deleteAndRestoreDoNothingTwiceAndDenyOtherUsers() {
        Debrief active = stored(debrief(briefing, entry(opA)));
        Briefing other = stored(briefing());
        Debrief deleted = stored(debrief(other).delete(CLOCK));

        service.delete(ALPHA, deleted.getId(), COMMANDER);
        service.delete(ALPHA, UUID.randomUUID(), PLAYER_A);
        assertThat(service.restore(ALPHA, active.getId(), COMMANDER)).isSameAs(active);
        verify(persistence, never()).save(any());

        assertThatThrownBy(() -> service.delete(ALPHA, active.getId(), PLAYER_A))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.restore(ALPHA, deleted.getId(), OTHER_COMMANDER))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.restore(BETA, deleted.getId(), ORGA))
                .isInstanceOf(DebriefNotFoundException.class);
        verify(persistence, never()).save(any());
    }

    // ---- helpers ----

    private HistoryEntry savedEntry() {
        ArgumentCaptor<HistoryEntry> entry = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence).save(any());
        verify(historyPersistence).append(entry.capture());
        return entry.getValue();
    }

    private Operative known(final Operative operative) {
        operativeStore.put(operative.getId(), operative);
        return operative;
    }

    private Briefing stored(final Briefing value) {
        briefingStore.put(value.getId(), value);
        return value;
    }

    private Debrief stored(final Debrief value) {
        debriefStore.put(value.getId(), value);
        return value;
    }

    private static OperativeParticipant confirmed(final Operative operative) {
        return OperativeParticipant.builder().operative(operative.getId()).status(ParticipationStatus.CONFIRMED).build();
    }

    private static List<UUID> operativesOf(final Optional<Debrief> debrief) {
        return debrief.orElseThrow().getTeam().stream().map(OperativeDebrief::getOperative).toList();
    }

    private static OperativeDebrief entry(final Operative operative) {
        return OperativeDebrief.builder().operative(operative.getId()).description("SYN text")
                .success(OutcomeLevel.GOOD).build();
    }

    private static Briefing briefing(final OperativeParticipant... team) {
        return Briefing.builder()
                .id(UUID.randomUUID())
                .version(1)
                .mission(UUID.randomUUID())
                .faction(ALPHA)
                .commander(COMMANDER_ID).commanderName("SYN Commander")
                .date(LATER)
                .location("SYN location")
                .team(List.of(team))
                .build();
    }

    private static Debrief debrief(final Briefing briefing, final OperativeDebrief... team) {
        return Debrief.builder()
                .id(UUID.randomUUID())
                .version(4)
                .created(EARLIER)
                .modified(EARLIER)
                .briefing(briefing.getId())
                .success(OutcomeLevel.SUCCESS)
                .description("SYN debrief")
                .team(List.of(team))
                .build();
    }

    // ---- domain events (ADR-053): no use case skips its event ----

    @Test
    void createPublishesACreatedEvent() {
        Debrief created = service.create(ALPHA, briefing.getId(), debrief(briefing, entry(opA)), " SYN text ",
                COMMANDER);

        DebriefEvent event = EventAsserts.assertEvent(events.single(DebriefEvent.class), DcisChange.CREATED,
                COMMANDER_ID, " SYN text ", HistoryEntries.change(HistoryOwner.of(created, briefing),
                        HistoryAction.CREATED));
        assertThat(event.debrief()).isEqualTo(created);
    }

    @Test
    void updatePublishesAnUpdatedEvent() {
        Debrief stored = stored(debrief(briefing, entry(opA)));

        Debrief updated = service.update(ALPHA, stored.getId(), Debrief.builder().version(stored.getVersion())
                .success(OutcomeLevel.OUTSTANDING).description("SYN changed").build(), null, COMMANDER);

        DebriefEvent event = EventAsserts.assertEvent(events.single(DebriefEvent.class), DcisChange.UPDATED,
                COMMANDER_ID, null, HistoryEntries.change(HistoryOwner.of(updated, briefing), HistoryAction.MODIFIED));
        assertThat(event.debrief()).isEqualTo(updated);
    }

    @Test
    void deletePublishesADeletedEventAndRestoreAnUpdatedEvent() {
        Debrief active = stored(debrief(briefing, entry(opA)));

        service.delete(ALPHA, active.getId(), COMMANDER);

        DebriefEvent deleted = EventAsserts.assertEvent(events.single(DebriefEvent.class), DcisChange.DELETED,
                COMMANDER_ID, null, HistoryEntries.change(HistoryOwner.of(active, briefing), HistoryAction.DELETED));
        assertThat(deleted.debrief().isDeleted()).isTrue();

        stored(deleted.debrief());
        service.restore(ALPHA, active.getId(), JUDGE);

        assertThat(events.history(DebriefEvent.class)).hasSize(2);
        DebriefEvent restored = EventAsserts.assertEvent(events.history(DebriefEvent.class).getLast(),
                DcisChange.UPDATED, JUDGE_ID, null,
                HistoryEntries.change(HistoryOwner.of(active, briefing), HistoryAction.RESTORED));
        assertThat(restored.debrief().isDeleted()).isFalse();
    }

    @Test
    void useCasesThatChangeNothingPublishNoEvent() {
        Debrief active = stored(debrief(briefing, entry(opA)));
        Briefing other = stored(briefing());
        Debrief deleted = stored(debrief(other).delete(CLOCK));

        service.delete(ALPHA, deleted.getId(), COMMANDER);
        service.restore(ALPHA, active.getId(), COMMANDER);

        assertThat(events.all).isEmpty();
    }

    /** A debrief takes the CED of its briefing, then that of the campaign (ADR-062). */
    @Test
    void aNewDebriefTakesTheCedOfItsBriefing() {
        LocalDate day = LocalDate.of(2018, 3, 10);
        briefingStore.put(briefing.getId(), briefing.toBuilder().ced(day).build());
        Debrief input = Debrief.builder().success(OutcomeLevel.GOOD).description("Made up.")
                .operativeDebrief(OperativeDebrief.builder().operative(opA.getId()).success(OutcomeLevel.GOOD)
                        .description("Made up.").build()).build();

        assertThat(service.create(ALPHA, briefing.getId(), input, null, JUDGE).getCed()).isEqualTo(day);
        briefingStore.put(briefing.getId(), briefing);
        assertThat(service.create(ALPHA, briefing.getId(), input, null, JUDGE).getCed()).isEqualTo(Campaign.START);
        assertThat(service.create(ALPHA, briefing.getId(), input.withCedOr(day.plusDays(1)), null, JUDGE).getCed())
                .isEqualTo(day.plusDays(1));
    }
}
