/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.BriefingFilter;
import de.paladinsinn.torg.dcis.application.port.in.BriefingNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidBriefingException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeBriefing;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeFilter;
import de.paladinsinn.torg.dcis.application.port.in.OperativeNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.ActivityType;
import de.paladinsinn.torg.dcis.application.port.in.ParticipantTile;
import de.paladinsinn.torg.dcis.application.port.in.ProfileName;
import de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException;
import de.paladinsinn.torg.dcis.application.port.out.BriefingPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.DebriefPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.MissionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.BriefingPolicy;
import de.paladinsinn.torg.dcis.domain.model.Campaign;
import de.paladinsinn.torg.dcis.domain.model.Debrief;
import de.paladinsinn.torg.dcis.domain.model.OutcomeLevel;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.Mission;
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

import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import de.paladinsinn.torg.dcis.domain.event.BriefingEvent;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.EventHistoryEntry;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;

import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ADMIN;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ADMIN_ID;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.COMMANDER_ID;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.JUDGE_ID;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.OTHER_COMMANDER_ID;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.PLAYER_A_ID;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.PLAYER_B_ID;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.WITHOUT_PROFILE;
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
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Roles, tenants (ADR-043), visibility, registrations, and history entries (ADR-053) of the briefing use cases.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BriefingServiceTest {
    private static final PageRequest PAGE = new PageRequest(0, 20);

    @Mock
    private BriefingPersistencePort persistence;
    @Mock
    private MissionPersistencePort missions;
    @Mock
    private OperativePersistencePort operatives;
    @Mock
    private DebriefPersistencePort debriefs;
    @Mock
    private HistoryPersistencePort historyPersistence;

    private final Map<UUID, Briefing> briefingStore = new HashMap<>();
    private final Map<UUID, Mission> missionStore = new HashMap<>();
    private final Map<UUID, Operative> operativeStore = new HashMap<>();

    private ArbitrationFixtures.RecordingEvents events;
    private BriefingService service;

    private static final UUID PLAYER_C_ID = UUID.fromString("00000000-0000-4000-8000-000000000b03");
    private static final UUID PLAYER_D_ID = UUID.fromString("00000000-0000-4000-8000-000000000b04");
    private static final UUID PLAYER_R_ID = UUID.fromString("00000000-0000-4000-8000-000000000b05");
    private static final OperativeCaller PLAYER_C = new OperativeCaller("test-player-c", Set.of("PLAYER"), PLAYER_C_ID);
    private static final OperativeCaller PLAYER_D = new OperativeCaller("test-player-d", Set.of("PLAYER"), PLAYER_D_ID);

    private Mission published;
    private Mission draft;
    private Operative opA;
    private Operative opA2;
    private Operative opB;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        events = ServiceFixtures.events(historyPersistence);
        service = new BriefingService(persistence, missions, operatives, debriefs, CATALOG, new BriefingPolicy(),
                events, CLOCK, () -> Campaign.START);
        when(persistence.findById(any())).thenAnswer(call -> Optional.ofNullable(briefingStore.get(call.getArgument(0))));
        when(persistence.save(any())).thenAnswer(call -> call.getArgument(0));
        when(missions.findById(any())).thenAnswer(call -> Optional.ofNullable(missionStore.get(call.getArgument(0))));
        when(missions.findByIds(any())).thenAnswer(call -> ((Collection<UUID>) call.getArgument(0)).stream()
                .map(missionStore::get).filter(Objects::nonNull).toList());
        when(operatives.findById(any()))
                .thenAnswer(call -> Optional.ofNullable(operativeStore.get(call.getArgument(0))));
        when(operatives.findByIds(any())).thenAnswer(call -> ((Collection<UUID>) call.getArgument(0)).stream()
                .map(operativeStore::get).filter(Objects::nonNull).toList());
        when(operatives.findByOwner(any(UUID.class))).thenAnswer(call -> operativeStore.values().stream()
                .filter(found -> call.getArgument(0).equals(found.getOwner())).toList());

        published = mission(true, ALPHA, BETA);
        draft = mission(false, ALPHA);
        opA = known(operative(PLAYER_A_ID, ALPHA));
        opA2 = known(operative(PLAYER_A_ID, ALPHA));
        opB = known(operative(PLAYER_B_ID, BETA));
    }

    @Test
    void requiresAllCollaborators() {
        BriefingPolicy policy = new BriefingPolicy();

        assertThatNullPointerException().isThrownBy(() -> new BriefingService(
                null, missions, operatives, debriefs, CATALOG, policy, events, CLOCK, () -> Campaign.START));
        assertThatNullPointerException().isThrownBy(() -> new BriefingService(
                persistence, null, operatives, debriefs, CATALOG, policy, events, CLOCK, () -> Campaign.START));
        assertThatNullPointerException().isThrownBy(() -> new BriefingService(
                persistence, missions, null, debriefs, CATALOG, policy, events, CLOCK, () -> Campaign.START));
        assertThatNullPointerException().isThrownBy(() -> new BriefingService(
                persistence, missions, operatives, null, CATALOG, policy, events, CLOCK, () -> Campaign.START));
        assertThatNullPointerException().isThrownBy(() -> new BriefingService(
                persistence, missions, operatives, debriefs, null, policy, events, CLOCK, () -> Campaign.START));
        assertThatNullPointerException().isThrownBy(() -> new BriefingService(
                persistence, missions, operatives, debriefs, CATALOG, null, events, CLOCK, () -> Campaign.START));
        assertThatNullPointerException().isThrownBy(() -> new BriefingService(
                persistence, missions, operatives, debriefs, CATALOG, policy, null, CLOCK, () -> Campaign.START));
        assertThatNullPointerException().isThrownBy(() -> new BriefingService(
                persistence, missions, operatives, debriefs, CATALOG, policy, events, null, () -> Campaign.START));
    }

    // ---- domain events (ADR-053): no use case skips its event ----

    @Test
    void createPublishesACreatedEvent() {
        Briefing created = service.create(briefing(published), " SYN text ", COMMANDER);

        BriefingEvent event = EventAsserts.assertEvent(events.single(BriefingEvent.class), DcisChange.CREATED,
                COMMANDER_ID, " SYN text ", HistoryEntries.change(HistoryOwner.of(created), HistoryAction.CREATED));
        assertThat(event.briefing()).isEqualTo(created);
    }

    @Test
    void anUpdateOfTheDateTheTimeZoneOrTheLocationPublishesARescheduledEvent() {
        Briefing stored = stored(briefing(published));

        Briefing moved = service.update(ALPHA, stored.getId(), Briefing.builder().faction(ALPHA).date(LATER.plusDays(1))
                .location(stored.getLocation()).build(), null, COMMANDER);
        stored(stored);
        Briefing relocated = service.update(ALPHA, stored.getId(), Briefing.builder().faction(ALPHA).date(LATER)
                .location("SYN other location").build(), null, COMMANDER);
        stored(stored);
        Briefing inOtherZone = service.update(ALPHA, stored.getId(), Briefing.builder().faction(ALPHA).date(LATER)
                .location(stored.getLocation()).timeZone("Pacific/Auckland").build(), null,
                COMMANDER);

        assertThat(events.history(BriefingEvent.class)).extracting(BriefingEvent::change)
                .containsExactly(DcisChange.RESCHEDULED, DcisChange.RESCHEDULED, DcisChange.RESCHEDULED);
        assertThat(events.history(BriefingEvent.class)).extracting(BriefingEvent::briefing)
                .containsExactly(moved, relocated, inOtherZone);
        EventAsserts.assertEvent(events.history(BriefingEvent.class).getFirst(), DcisChange.RESCHEDULED, COMMANDER_ID,
                null, HistoryEntries.change(HistoryOwner.of(moved), HistoryAction.MODIFIED));
    }

    @Test
    void anUpdateWithoutAChangeOfDateZoneAndLocationPublishesAnUpdatedEvent() {
        Briefing stored = stored(briefing(published));

        Briefing updated = service.update(ALPHA, stored.getId(), Briefing.builder().faction(BETA).date(LATER)
                .location(stored.getLocation()).build(), "SYN text", COMMANDER);

        BriefingEvent event = EventAsserts.assertEvent(events.single(BriefingEvent.class), DcisChange.UPDATED,
                COMMANDER_ID, "SYN text", HistoryEntries.change(HistoryOwner.of(updated), HistoryAction.MODIFIED));
        assertThat(event.briefing().getFaction()).isEqualTo(BETA);
    }

    @Test
    void deletePublishesADeletedEventAndRestoreAnUpdatedEvent() {
        Briefing stored = stored(briefing(published));

        service.delete(ALPHA, stored.getId(), COMMANDER);

        BriefingEvent deleted = EventAsserts.assertEvent(events.single(BriefingEvent.class), DcisChange.DELETED,
                COMMANDER_ID, null, HistoryEntries.change(HistoryOwner.of(stored), HistoryAction.DELETED));
        assertThat(deleted.briefing().isDeleted()).isTrue();

        stored(deleted.briefing());
        service.restore(ALPHA, stored.getId(), ADMIN);

        assertThat(events.history(BriefingEvent.class)).hasSize(2);
        BriefingEvent restored = EventAsserts.assertEvent(events.history(BriefingEvent.class).getLast(),
                DcisChange.UPDATED, ADMIN_ID, null,
                HistoryEntries.change(HistoryOwner.of(stored), HistoryAction.RESTORED));
        assertThat(restored.briefing().isDeleted()).isFalse();
    }

    @Test
    void registeringPublishesARegistrationChangedEventWithTheEntriesOfBriefingOperativeAndProfile() {
        Briefing stored = stored(briefing(published));
        when(historyPersistence.append(any())).thenAnswer(call -> call.getArgument(0));

        Briefing result = service.register(ALPHA, stored.getId(), opA.getId(), PLAYER_A);

        BriefingEvent event = EventAsserts.assertEvent(events.single(BriefingEvent.class),
                DcisChange.REGISTRATION_CHANGED, PLAYER_A_ID, null,
                HistoryEntries.registration(HistoryOwner.of(stored), HistoryAction.REGISTERED, opA.getId(),
                        PLAYER_A_ID).toArray(new EventHistoryEntry[0]));
        assertThat(event.briefing().participant(opA.getId())).isPresent();
        assertThat(result.participant(opA.getId())).isPresent();
        assertThat(events.entries).extracting(HistoryEntry::getOwnerType).containsExactly(
                HistoryOwnerType.BRIEFING, HistoryOwnerType.OPERATIVE, HistoryOwnerType.USER_PROFILE);
        assertThat(events.entries).extracting(HistoryEntry::getData).containsExactly(
                "Registered operative " + opA.getId(), "Registered for briefing " + stored.getId(),
                "Registered operative " + opA.getId() + " for briefing " + stored.getId());
    }

    @Test
    void confirmingAndApprovingPublishRegistrationChangedEventsWithTheirOwnActions() {
        Briefing tentative = stored(briefing(published, participant(opA, ParticipationStatus.TENTATIVE)));

        service.confirm(ALPHA, tentative.getId(), opA.getId(), false, COMMANDER);

        EventAsserts.assertEvent(events.single(BriefingEvent.class), DcisChange.REGISTRATION_CHANGED, COMMANDER_ID,
                null, HistoryEntries.registration(HistoryOwner.of(tentative), HistoryAction.CONFIRMED, opA.getId(),
                        COMMANDER_ID).toArray(new EventHistoryEntry[0]));

        // The owner consents, the commander has not yet: the registration is approved, not confirmed.
        Briefing waiting = stored(briefing(published).toBuilder().team(List.of(
                OperativeParticipant.registered(opA.getId(), false, false))).build());
        service.confirm(ALPHA, waiting.getId(), opA.getId(), false, PLAYER_A);

        assertThat(events.history(BriefingEvent.class)).hasSize(2);
        BriefingEvent approved = EventAsserts.assertEvent(events.history(BriefingEvent.class).getLast(),
                DcisChange.REGISTRATION_CHANGED, PLAYER_A_ID, null,
                HistoryEntries.registration(HistoryOwner.of(waiting), HistoryAction.APPROVED, opA.getId(),
                        PLAYER_A_ID).toArray(new EventHistoryEntry[0]));
        assertThat(approved.briefing().participant(opA.getId()).orElseThrow().getStatus())
                .isEqualTo(ParticipationStatus.TENTATIVE);
    }

    @Test
    void addingPublishesARegistrationChangedEvent() {
        Briefing stored = stored(briefing(published));

        service.add(ALPHA, stored.getId(), opA.getId(), false, COMMANDER);

        BriefingEvent event = EventAsserts.assertEvent(events.single(BriefingEvent.class),
                DcisChange.REGISTRATION_CHANGED, COMMANDER_ID, null,
                HistoryEntries.registration(HistoryOwner.of(stored), HistoryAction.ADDED, opA.getId(),
                        COMMANDER_ID).toArray(new EventHistoryEntry[0]));
        assertThat(event.briefing().participant(opA.getId())).isPresent();
    }

    @Test
    void decliningPublishesARegistrationChangedEvent() {
        Briefing stored = stored(briefing(published, participant(opA, ParticipationStatus.CONFIRMED)));

        service.decline(ALPHA, stored.getId(), opA.getId(), COMMANDER);

        BriefingEvent event = EventAsserts.assertEvent(events.single(BriefingEvent.class),
                DcisChange.REGISTRATION_CHANGED, COMMANDER_ID, null,
                HistoryEntries.registration(HistoryOwner.of(stored), HistoryAction.DECLINED, opA.getId(),
                        COMMANDER_ID).toArray(new EventHistoryEntry[0]));
        assertThat(event.briefing().participant(opA.getId()).orElseThrow().getStatus())
                .isEqualTo(ParticipationStatus.DECLINED);
    }

    @Test
    void unregisteringPublishesARegistrationChangedEvent() {
        Briefing stored = stored(briefing(published, participant(opA, ParticipationStatus.TENTATIVE)));

        service.unregister(ALPHA, stored.getId(), opA.getId(), PLAYER_A);

        BriefingEvent event = EventAsserts.assertEvent(events.single(BriefingEvent.class),
                DcisChange.REGISTRATION_CHANGED, PLAYER_A_ID, null,
                HistoryEntries.registration(HistoryOwner.of(stored), HistoryAction.UNREGISTERED, opA.getId(),
                        PLAYER_A_ID).toArray(new EventHistoryEntry[0]));
        assertThat(event.briefing().participant(opA.getId())).isEmpty();
    }

    @Test
    void useCasesThatChangeNothingPublishNoEvent() {
        Briefing confirmed = stored(briefing(published, participant(opA, ParticipationStatus.CONFIRMED)));
        Briefing deleted = stored(briefing(published).delete(CLOCK));

        service.confirm(ALPHA, confirmed.getId(), opA.getId(), false, COMMANDER);
        service.restore(ALPHA, confirmed.getId(), COMMANDER);
        service.delete(ALPHA, deleted.getId(), COMMANDER);

        assertThat(events.all).isEmpty();
    }

    // ---- reading ----

    @Test
    void signedInUsersSeeBriefingsOfPublishedMissionsButOnlyEditorsAndHandlersTheCommander() {
        Briefing briefing = stored(briefing(published, participant(opA, ParticipationStatus.TENTATIVE)));

        assertThat(commanderSeenBy(briefing, COMMANDER)).isEqualTo(COMMANDER_ID);
        assertThat(commanderSeenBy(briefing, JUDGE)).isEqualTo(COMMANDER_ID);
        assertThat(commanderSeenBy(briefing, PLAYER_A)).isEqualTo(COMMANDER_ID);
        assertThat(service.findByIdForRequest(briefing.getId(), ALPHA, false, PLAYER_B)).get()
                .extracting(Briefing::getCommander).isNull();
        assertThat(service.findByIdForRequest(briefing.getId(), ALPHA, false, OTHER_COMMANDER)).get()
                .extracting(Briefing::getCommander).isNull();
        assertThat(service.findByIdForRequest(briefing.getId(), ALPHA, false, ANONYMOUS)).isEmpty();
    }

    @Test
    void briefingsOfUnpublishedMissionsAreVisibleToEditorsAndHandlersOnly() {
        Briefing briefing = stored(briefing(draft, participant(opA, ParticipationStatus.TENTATIVE)));

        assertThat(service.findByIdForRequest(briefing.getId(), ALPHA, false, COMMANDER)).isPresent();
        assertThat(service.findByIdForRequest(briefing.getId(), ALPHA, false, ORGA)).isPresent();
        assertThat(commanderSeenBy(briefing, PLAYER_A)).isEqualTo(COMMANDER_ID);
        assertThat(service.findByIdForRequest(briefing.getId(), ALPHA, false, PLAYER_B)).isEmpty();
        assertThat(service.findByIdForRequest(briefing.getId(), ALPHA, false, OTHER_COMMANDER)).isEmpty();
    }

    @Test
    void briefingsWithoutMissionOrOfAnotherOrUnknownFactionAreNotFound() {
        Briefing orphan = stored(briefing(mission(true, ALPHA)));
        missionStore.remove(orphan.getMission());
        Briefing alpha = stored(briefing(published));
        Briefing unknownFaction = stored(briefing(published).toBuilder().faction(UNKNOWN).build());

        assertThat(service.findByIdForRequest(orphan.getId(), ALPHA, false, ADMIN)).isEmpty();
        assertThat(service.findByIdForRequest(alpha.getId(), BETA, false, ADMIN)).isEmpty();
        assertThat(service.findByIdForRequest(alpha.getId(), null, false, ADMIN)).contains(alpha);
        assertThat(service.findByIdForRequest(unknownFaction.getId(), null, false, ADMIN)).isEmpty();
        assertThat(service.findByIdForRequest(UUID.randomUUID(), ALPHA, false, ADMIN)).isEmpty();
    }

    @Test
    void deletedBriefingsAreShownOnRequestToManagersOnly() {
        Briefing deleted = stored(briefing(published).delete(CLOCK));

        assertThat(service.findByIdForRequest(deleted.getId(), ALPHA, false, ORGA)).isEmpty();
        assertThat(service.findByIdForRequest(deleted.getId(), ALPHA, true, ORGA)).contains(deleted);
        assertThatThrownBy(() -> service.findByIdForRequest(deleted.getId(), ALPHA, true, COMMANDER))
                .isInstanceOf(OperativeAccessDeniedException.class);
    }

    @Test
    void aDeclinedRegistrationGrantsNeitherReadingNorTheCommander() {
        Briefing hidden = stored(briefing(draft, participant(opA, ParticipationStatus.DECLINED)));
        Briefing open = stored(briefing(published, participant(opA, ParticipationStatus.DECLINED)));
        Briefing confirmed = stored(briefing(draft, participant(opA, ParticipationStatus.CONFIRMED)));

        assertThat(service.findByIdForRequest(hidden.getId(), ALPHA, false, PLAYER_A)).isEmpty();
        assertThat(service.findByIdForRequest(open.getId(), ALPHA, false, PLAYER_A)).get()
                .extracting(Briefing::getCommander).isNull();
        assertThat(commanderSeenBy(confirmed, PLAYER_A)).isEqualTo(COMMANDER_ID);
        assertThat(service.findByIdForRequest(hidden.getId(), ALPHA, false, COMMANDER)).isPresent();
    }

    @Test
    void anUnknownRegisteredOperativeMakesNobodyAHandler() {
        UUID vanished = UUID.randomUUID();
        Briefing briefing = stored(briefing(published, OperativeParticipant.tentative(vanished)));

        assertThat(service.findByIdForRequest(briefing.getId(), ALPHA, false, PLAYER_A)).get()
                .extracting(Briefing::getCommander).isNull();
    }

    @Test
    void searchMasksTheCommanderForReadersWhoHandleNoParticipant() {
        Briefing handled = briefing(published, participant(opA, ParticipationStatus.CONFIRMED));
        Briefing foreign = briefing(published);
        Page<Briefing> page = new Page<>(List.of(handled, foreign), 0, 20, 2);
        when(persistence.search(ALPHA, BriefingFilter.all(), PLAYER_A_ID, PAGE)).thenReturn(page);
        when(persistence.search(ALPHA, BriefingFilter.all(), null, PAGE)).thenReturn(page);

        assertThat(service.search(ALPHA, BriefingFilter.all(), PAGE, PLAYER_A).content())
                .extracting(Briefing::getCommander).containsExactly(COMMANDER_ID, null);
        assertThat(service.search(ALPHA, BriefingFilter.all(), PAGE, JUDGE).content())
                .extracting(Briefing::getCommander).containsExactly(COMMANDER_ID, COMMANDER_ID);
    }

    @Test
    void searchOfBriefingsWithoutTeamsLoadsNoOperatives() {
        Page<Briefing> page = new Page<>(List.of(briefing(published)), 0, 20, 1);
        when(persistence.search(ALPHA, BriefingFilter.ofCommander(COMMANDER_ID), COMMANDER_ID, PAGE))
                .thenReturn(page);

        assertThat(service.search(ALPHA, BriefingFilter.ofCommander(COMMANDER_ID), PAGE, COMMANDER).content())
                .extracting(Briefing::getCommander).containsExactly(COMMANDER_ID);
        verify(operatives, never()).findByIds(any());
    }

    @Test
    void searchNeedsASignedInCallerAKnownFactionAndOwnCommanderFilters() {
        when(persistence.search(any(), any(), any(), any())).thenReturn(new Page<>(List.of(), 0, 20, 0));

        assertThatThrownBy(() -> service.search(ALPHA, BriefingFilter.all(), PAGE, ANONYMOUS))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.search(UNKNOWN, BriefingFilter.all(), PAGE, ORGA))
                .isInstanceOf(UnknownFactionException.class);
        assertThatThrownBy(() -> service.search(ALPHA, new BriefingFilter(null, null, null, null, true), PAGE,
                ANONYMOUS)).isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.search(ALPHA, BriefingFilter.ofCommander(COMMANDER_ID), PAGE,
                OTHER_COMMANDER)).isInstanceOf(OperativeAccessDeniedException.class);
        verify(persistence, never()).search(any(), any(), any(), any());

        assertThat(service.search(ALPHA, BriefingFilter.ofCommander(null), PAGE, PLAYER_A).content()).isEmpty();
        assertThat(service.search(ALPHA, BriefingFilter.ofCommander(COMMANDER_ID), PAGE, ORGA).content())
                .isEmpty();
        assertThat(service.search(ALPHA, new BriefingFilter(null, null, null, null, true), PAGE, ADMIN).content())
                .isEmpty();
        assertThat(service.search(ALPHA, new BriefingFilter(null, null, null, null, true), PAGE, PLAYER_A).content())
                .isEmpty();
    }

    @Test
    void theCommanderListsOwnDeletedBriefingsInTheNarrowViewAndManagersInFull() {
        Briefing deleted = briefing(published, participant(opA, ParticipationStatus.CONFIRMED)).delete(CLOCK);
        Briefing active = briefing(published, participant(opA, ParticipationStatus.CONFIRMED));
        BriefingFilter filter = new BriefingFilter(null, COMMANDER_ID, null, null, true);
        Page<Briefing> page = new Page<>(List.of(deleted, active), 0, 20, 2);
        when(persistence.search(ALPHA, filter, COMMANDER_ID, PAGE)).thenReturn(page);
        when(persistence.search(ALPHA, filter, null, PAGE)).thenReturn(page);

        List<Briefing> own = service.search(ALPHA, filter, PAGE, COMMANDER).content();
        List<Briefing> all = service.search(ALPHA, filter, PAGE, ORGA).content();

        assertThat(own.getFirst().getTeam()).isEmpty();
        assertThat(own.getFirst().getDeleted()).isEqualTo(NOW);
        assertThat(own.getFirst().getCommander()).isEqualTo(COMMANDER_ID);
        assertThat(own.getFirst().getMission()).isEqualTo(published.getId());
        assertThat(own.getFirst().getLocation()).isEqualTo("SYN location");
        assertThat(own.getFirst().getDate()).isEqualTo(LATER);
        assertThat(own.getLast().getTeam()).hasSize(1);
        assertThat(all).extracting(briefing -> briefing.getTeam().size()).containsExactly(1, 1);
    }

    @Test
    void playersAskingForDeletedBriefingsGetNoErrorButOnlyTheNarrowView() {
        Briefing deleted = briefing(published, participant(opA, ParticipationStatus.CONFIRMED)).delete(CLOCK);
        BriefingFilter filter = new BriefingFilter(null, null, null, null, true);
        when(persistence.search(ALPHA, filter, PLAYER_A_ID, PAGE))
                .thenReturn(new Page<>(List.of(deleted), 0, 20, 1));

        assertThat(service.search(ALPHA, filter, PAGE, PLAYER_A).content()).singleElement()
                .satisfies(briefing -> {
                    assertThat(briefing.getTeam()).isEmpty();
                    assertThat(briefing.isDeleted()).isTrue();
                });
    }

    @Test
    void briefingsOfAnOperativeShowMissionStatusFactionAndDebrief() {
        Mission vanished = mission(true, BETA);
        missionStore.remove(vanished.getId());
        Briefing confirmed = briefing(published, participant(opA, ParticipationStatus.CONFIRMED));
        Briefing crossFaction = briefing(vanished, participant(opA, ParticipationStatus.TENTATIVE)).toBuilder()
                .faction(BETA).build();
        Briefing notInTeam = briefing(published);
        when(persistence.findByParticipant(opA.getId(), false, null, PAGE))
                .thenReturn(new Page<>(List.of(confirmed, crossFaction, notInTeam), 0, 20, 3));
        when(debriefs.findByBriefings(List.of(confirmed.getId(), crossFaction.getId(), notInTeam.getId())))
                .thenReturn(List.of(
                        debrief(confirmed, OperativeDebrief.builder().operative(opA.getId())
                                .success(OutcomeLevel.GOOD).description("SYN text").build()),
                        debrief(crossFaction, OperativeDebrief.builder().operative(opA.getId())
                                .success(OutcomeLevel.OUTSTANDING).description("SYN text").build()).delete(CLOCK),
                        debrief(notInTeam)));

        Page<OperativeBriefing> result = service.briefingsOfOperative(opA.getId(), ALPHA, false, PAGE, PLAYER_A);

        assertThat(result.totalElements()).isEqualTo(3);
        assertThat(result.content()).extracting(OperativeBriefing::briefing, OperativeBriefing::missionName,
                        OperativeBriefing::faction, OperativeBriefing::status, OperativeBriefing::crossFaction,
                        OperativeBriefing::success)
                .containsExactly(
                        tuple(confirmed.getId(), "SYN Mission", ALPHA, ParticipationStatus.CONFIRMED, false,
                                OutcomeLevel.GOOD),
                        tuple(crossFaction.getId(), null, BETA, ParticipationStatus.TENTATIVE, true, null),
                        tuple(notInTeam.getId(), "SYN Mission", ALPHA, null, false, null));
        assertThat(result.content().getFirst().mission()).isEqualTo(published.getId());
        assertThat(result.content().getFirst().date()).isEqualTo(LATER);
        assertThat(result.content().getFirst().location()).isEqualTo("SYN location");
        assertThat(result.content().getFirst().deleted()).isNull();
    }

    @Test
    void briefingsOfAnOperativeAreFilteredForOtherReadersAndHiddenFromAnonymousCallers() {
        Page<Briefing> empty = new Page<>(List.of(), 0, 20, 0);
        when(persistence.findByParticipant(any(), anyBoolean(), any(), any())).thenReturn(empty);

        service.briefingsOfOperative(opA.getId(), null, false, PAGE, PLAYER_B);
        verify(persistence).findByParticipant(opA.getId(), false, PLAYER_B_ID, PAGE);
        service.briefingsOfOperative(opA.getId(), ALPHA, true, PAGE, JUDGE);
        verify(persistence).findByParticipant(opA.getId(), true, null, PAGE);

        Page<OperativeBriefing> anonymous = service.briefingsOfOperative(opA.getId(), ALPHA, false,
                new PageRequest(2, 5), ANONYMOUS);
        assertThat(anonymous.content()).isEmpty();
        assertThat(anonymous.page()).isEqualTo(2);
        assertThat(anonymous.size()).isEqualTo(5);
        assertThat(anonymous.totalElements()).isZero();
        assertThatThrownBy(() -> service.briefingsOfOperative(opA.getId(), ALPHA, true, PAGE, PLAYER_A))
                .isInstanceOf(OperativeAccessDeniedException.class);
    }

    @Test
    void theSuccessOfTheDebriefIsShownOnlyToReadersOfTheDebrief() {
        Operative opC = known(operative(PLAYER_C_ID, ALPHA));
        Operative opD = known(operative(PLAYER_D_ID, ALPHA));
        // opC was debriefed, but the commander declined its registration later: its handler no longer reads.
        Briefing briefing = briefing(published, participant(opA, ParticipationStatus.CONFIRMED),
                participant(opB, ParticipationStatus.TENTATIVE), participant(opC, ParticipationStatus.DECLINED),
                participant(opD, ParticipationStatus.CONFIRMED), OperativeParticipant.builder()
                        .operative(UUID.randomUUID()).status(ParticipationStatus.CONFIRMED).build());
        when(persistence.findByParticipant(eq(opA.getId()), anyBoolean(), any(), any()))
                .thenReturn(new Page<>(List.of(briefing), 0, 20, 1));
        when(debriefs.findByBriefings(any())).thenReturn(List.of(debrief(briefing,
                OperativeDebrief.builder().operative(opA.getId()).success(OutcomeLevel.GOOD).build(),
                OperativeDebrief.builder().operative(opC.getId()).success(OutcomeLevel.SUCCESS).build())));

        assertThat(successSeenBy(opA, PLAYER_B)).isNull();
        assertThat(successSeenBy(opA, OTHER_COMMANDER)).isNull();
        assertThat(successSeenBy(opA, PLAYER_C)).isNull();
        assertThat(successSeenBy(opA, COMMANDER)).isEqualTo(OutcomeLevel.GOOD);
        // PLAYER_D reads the debrief through the own operative opD, but not the personal rating of opA.
        assertThat(successSeenBy(opA, PLAYER_D)).isNull();
        assertThat(successSeenBy(opA, PLAYER_A)).isEqualTo(OutcomeLevel.GOOD);
        assertThat(successSeenBy(opA, ORGA)).isEqualTo(OutcomeLevel.GOOD);
        verify(persistence).findByParticipant(opA.getId(), false, PLAYER_B_ID, PAGE);
    }

    @Test
    void thePersonalRatingCarriesTheTextAndTheDebriefOnlyForTheCommanderTheManagersAndTheHandler() {
        Operative opD = known(operative(PLAYER_D_ID, ALPHA));
        Briefing briefing = briefing(published, participant(opA, ParticipationStatus.CONFIRMED),
                participant(opD, ParticipationStatus.CONFIRMED));
        Debrief debrief = debrief(briefing, OperativeDebrief.builder().operative(opA.getId())
                .success(OutcomeLevel.FAILED).description("SYN rating").build());
        when(persistence.findByParticipant(eq(opA.getId()), anyBoolean(), any(), any()))
                .thenReturn(new Page<>(List.of(briefing), 0, 20, 1));
        when(debriefs.findByBriefings(any())).thenReturn(List.of(debrief));

        for (OperativeCaller reader : List.of(PLAYER_A, COMMANDER, ORGA)) {
            OperativeBriefing seen = service.briefingsOfOperative(opA.getId(), ALPHA, false, PAGE, reader).content()
                    .getFirst();
            assertThat(List.of(seen.success(), seen.successText(), seen.debrief()))
                    .containsExactly(OutcomeLevel.FAILED, "SYN rating", debrief.getId());
        }
        OperativeBriefing other = service.briefingsOfOperative(opA.getId(), ALPHA, false, PAGE, PLAYER_D).content()
                .getFirst();
        assertThat(other.success()).isNull();
        assertThat(other.successText()).isNull();
        assertThat(other.debrief()).as("no arbitration from the tile of an operative of another handler").isNull();
    }

    @Test
    void theOwnerWithoutAConfirmedRegistrationGetsNeitherTheRatingNorTheDebrief() {
        Briefing declined = briefing(published, participant(opA, ParticipationStatus.DECLINED));
        Briefing tentative = briefing(published, participant(opA, ParticipationStatus.TENTATIVE));
        when(persistence.findByParticipant(eq(opA.getId()), anyBoolean(), any(), any()))
                .thenReturn(new Page<>(List.of(declined, tentative), 0, 20, 2));
        // opA was debriefed in both briefings before the registration changed.
        when(debriefs.findByBriefings(any())).thenReturn(List.of(
                debrief(declined, OperativeDebrief.builder().operative(opA.getId()).success(OutcomeLevel.GOOD)
                        .description("SYN rating").build()),
                debrief(tentative, OperativeDebrief.builder().operative(opA.getId()).success(OutcomeLevel.GOOD)
                        .description("SYN rating").build())));

        assertThat(service.briefingsOfOperative(opA.getId(), ALPHA, false, PAGE, PLAYER_A).content())
                .extracting(OperativeBriefing::success, OperativeBriefing::successText, OperativeBriefing::debrief)
                .containsExactly(tuple(null, null, null), tuple(null, null, null));
        assertThat(service.briefingsOfOperative(opA.getId(), ALPHA, false, PAGE, ORGA).content())
                .as("only a confirmed registration carries a personal rating, as on the report")
                .extracting(OperativeBriefing::successText).containsOnlyNulls();
    }

    @Test
    void briefingsOfMissingForeignOrUnknownFactionOperativesAreNotFound() {
        Operative lost = known(operative(PLAYER_A_ID, UNKNOWN));

        assertThatThrownBy(() -> service.briefingsOfOperative(UUID.randomUUID(), ALPHA, false, PAGE, ORGA))
                .isInstanceOf(OperativeNotFoundException.class);
        assertThatThrownBy(() -> service.briefingsOfOperative(opA.getId(), BETA, false, PAGE, ORGA))
                .isInstanceOf(OperativeNotFoundException.class);
        assertThatThrownBy(() -> service.briefingsOfOperative(lost.getId(), null, false, PAGE, ORGA))
                .isInstanceOf(OperativeNotFoundException.class);
    }

    @Test
    void participantsAreShownAsTilesOfTheKnownOperatives() {
        Operative retired = known(operative(PLAYER_C_ID, ALPHA).retire(CLOCK));
        Briefing briefing = stored(briefing(published, participant(opA, ParticipationStatus.CONFIRMED),
                participant(opB, ParticipationStatus.TENTATIVE), participant(retired, ParticipationStatus.DECLINED),
                OperativeParticipant.tentative(UUID.randomUUID())));

        List<ParticipantTile> tiles = service.participants(briefing.getId(), ALPHA, PLAYER_B);

        assertThat(tiles).extracting(ParticipantTile::operative, ParticipantTile::status,
                        ParticipantTile::crossFaction, ParticipantTile::retired)
                .containsExactlyInAnyOrder(
                        tuple(opA.getId(), ParticipationStatus.CONFIRMED, false, false),
                        tuple(opB.getId(), ParticipationStatus.TENTATIVE, true, false),
                        tuple(retired.getId(), ParticipationStatus.DECLINED, false, true));
        ParticipantTile tileOfB = tiles.stream().filter(tile -> tile.operative().equals(opB.getId())).findFirst()
                .orElseThrow();
        assertThat(tileOfB.name()).isEqualTo(opB.getName());
        assertThat(tileOfB.faction()).isEqualTo(BETA);
        assertThat(tileOfB.cosm()).isEqualTo(Operative.CORE_EARTH);
        assertThat(tileOfB.occupation()).isEqualTo("SYN occupation");
        assertThat(tileOfB.portraitUrl()).isEqualTo("https://example.org/syn.png");
        assertThat(tileOfB.clearance()).isEqualTo(opB.getClearance());
        assertThatThrownBy(() -> service.participants(briefing.getId(), ALPHA, ANONYMOUS))
                .isInstanceOf(BriefingNotFoundException.class).hasMessageContaining(briefing.getId().toString());
    }

    @Test
    void operativesOfAMissionAreTheConfirmedOnesOnceEachSortedByName() {
        Operative aaron = known(operative(PLAYER_C_ID, BETA).toBuilder().name("SYN Aaron").build());
        Briefing first = briefing(published, participant(opA, ParticipationStatus.CONFIRMED),
                participant(opB, ParticipationStatus.TENTATIVE), OperativeParticipant.builder()
                        .operative(UUID.randomUUID()).status(ParticipationStatus.CONFIRMED).build());
        Briefing second = briefing(published, participant(opA, ParticipationStatus.CONFIRMED),
                participant(aaron, ParticipationStatus.CONFIRMED));
        when(persistence.findByMission(published.getId(), ALPHA, null)).thenReturn(List.of(first, second));
        when(persistence.findByMission(published.getId(), ALPHA, PLAYER_A_ID)).thenReturn(List.of(second));

        assertThat(service.operativesOfMission(published.getId(), ALPHA, ORGA))
                .extracting(ParticipantTile::operative, ParticipantTile::crossFaction)
                .containsExactly(tuple(aaron.getId(), true), tuple(opA.getId(), false));
        assertThat(service.operativesOfMission(published.getId(), ALPHA, PLAYER_A)).hasSize(2);
        assertThat(service.operativesOfMission(published.getId(), ALPHA, ANONYMOUS)).isEmpty();
    }

    @Test
    void commandersOfAMissionAreTheOnesTheCallerMaySee() {
        Briefing handled = briefing(published, participant(opA, ParticipationStatus.TENTATIVE));
        Briefing otherHandled = briefing(published, participant(opA2, ParticipationStatus.CONFIRMED));
        Briefing foreign = briefing(published).toBuilder().commander(OTHER_COMMANDER_ID).commanderName("SYN Commander B").build();
        when(persistence.findByMission(eq(published.getId()), eq(ALPHA), any()))
                .thenReturn(List.of(foreign, handled, otherHandled));

        assertThat(service.commandersOfMission(published.getId(), ALPHA, PLAYER_A))
                .containsExactly(new ProfileName(COMMANDER_ID, "SYN Commander"));
        assertThat(service.commandersOfMission(published.getId(), ALPHA, OTHER_COMMANDER))
                .containsExactly(new ProfileName(OTHER_COMMANDER_ID, "SYN Commander B"));
        assertThat(service.commandersOfMission(published.getId(), ALPHA, ADMIN))
                .containsExactly(new ProfileName(COMMANDER_ID, "SYN Commander"),
                        new ProfileName(OTHER_COMMANDER_ID, "SYN Commander B"));
        assertThat(service.commandersOfMission(published.getId(), ALPHA, ANONYMOUS)).isEmpty();
        verify(persistence).findByMission(published.getId(), ALPHA, PLAYER_A_ID);
        verify(persistence).findByMission(published.getId(), ALPHA, null);
    }

    @Test
    void aCallerWithoutAProfileCreatesNoBriefing() {
        assertThatThrownBy(() -> service.create(briefing(published), null, WITHOUT_PROFILE))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verify(persistence, never()).save(any());
    }

    @Test
    void commandersOfAMissionSkipUnknownCommandersAndAreSortedByNameThenId() {
        UUID lowId = UUID.fromString("00000000-0000-4000-8000-000000000c01");
        UUID highId = UUID.fromString("00000000-0000-4000-8000-000000000c02");
        UUID unnamedId = UUID.fromString("00000000-0000-4000-8000-000000000c03");
        Briefing pseudonymized = briefing(published).toBuilder().commander(null).commanderName(null).build();
        Briefing lower = briefing(published).toBuilder().commander(highId).commanderName("syn bravo").build();
        Briefing sameNameLowerId = briefing(published).toBuilder().commander(lowId).commanderName("SYN Bravo")
                .build();
        Briefing alpha = briefing(published).toBuilder().commander(OTHER_COMMANDER_ID).commanderName("SYN Alpha")
                .build();
        Briefing unnamed = briefing(published).toBuilder().commander(unnamedId).commanderName(null).build();
        Briefing duplicate = briefing(published).toBuilder().commander(OTHER_COMMANDER_ID)
                .commanderName("SYN Alpha").build();
        when(persistence.findByMission(eq(published.getId()), eq(ALPHA), any()))
                .thenReturn(List.of(pseudonymized, lower, sameNameLowerId, alpha, unnamed, duplicate));

        assertThat(service.commandersOfMission(published.getId(), ALPHA, ADMIN))
                .containsExactly(new ProfileName(unnamedId, null),
                        new ProfileName(OTHER_COMMANDER_ID, "SYN Alpha"),
                        new ProfileName(lowId, "SYN Bravo"),
                        new ProfileName(highId, "syn bravo"));
    }

    // ---- registration views ----

    @Test
    void includeDeletedShowsTheTeamOfADeletedBriefingToManagersOnly() {
        Briefing deleted = stored(briefing(published, participant(opA, ParticipationStatus.CONFIRMED)).delete(CLOCK));

        assertThat(service.participants(deleted.getId(), ALPHA, true, ORGA)).extracting(ParticipantTile::operative)
                .containsExactly(opA.getId());
        assertThatThrownBy(() -> service.participants(deleted.getId(), ALPHA, false, ORGA))
                .isInstanceOf(BriefingNotFoundException.class);
        assertThatThrownBy(() -> service.participants(deleted.getId(), ALPHA, true, PLAYER_A))
                .isInstanceOf(OperativeAccessDeniedException.class);
    }

    @Test
    void mayRegisterTellsWhetherARegistrationWouldBeAccepted() {
        Operative retired = known(operative(PLAYER_A_ID, ALPHA).retire(CLOCK));
        Briefing open = stored(briefing(published));
        Briefing hidden = stored(briefing(draft));
        Briefing deleted = stored(briefing(published).delete(CLOCK));
        Briefing registered = stored(briefing(published, participant(opA, ParticipationStatus.TENTATIVE)));
        Briefing declined = stored(briefing(published, participant(opA, ParticipationStatus.DECLINED)));

        assertThat(service.mayRegister(ALPHA, open.getId(), opA.getId(), PLAYER_A)).isTrue();
        assertThat(service.mayRegister(null, open.getId(), opB.getId(), PLAYER_B)).isTrue();
        assertThat(service.mayRegister(ALPHA, hidden.getId(), opA.getId(), COMMANDER)).isTrue();
        assertThat(service.mayRegister(ALPHA, hidden.getId(), opA.getId(), PLAYER_A)).isFalse();
        assertThat(service.mayRegister(ALPHA, open.getId(), opB.getId(), PLAYER_A)).isFalse();
        assertThat(service.mayRegister(ALPHA, open.getId(), retired.getId(), PLAYER_A)).isFalse();
        assertThat(service.mayRegister(ALPHA, open.getId(), UUID.randomUUID(), PLAYER_A)).isFalse();
        assertThat(service.mayRegister(ALPHA, deleted.getId(), opA.getId(), PLAYER_A)).isFalse();
        assertThat(service.mayRegister(BETA, open.getId(), opA.getId(), PLAYER_A)).isFalse();
        assertThat(service.mayRegister(ALPHA, UUID.randomUUID(), opA.getId(), PLAYER_A)).isFalse();
        assertThat(service.mayRegister(ALPHA, registered.getId(), opA.getId(), PLAYER_A)).isFalse();
        assertThat(service.mayRegister(ALPHA, registered.getId(), opA.getId(), COMMANDER)).isFalse();
        assertThat(service.mayRegister(ALPHA, declined.getId(), opA.getId(), PLAYER_A)).isFalse();
        assertThat(service.mayRegister(ALPHA, declined.getId(), opA.getId(), COMMANDER)).isTrue();
        verify(persistence, never()).save(any());
    }

    // ---- create ----

    @Test
    void commandersCreateBriefingsAndBecomeTheirCommander() {
        Briefing submitted = briefing(published, participant(opA, ParticipationStatus.CONFIRMED)).toBuilder()
                .commander(UUID.randomUUID()).commanderName("forged").deleted(EARLIER).build();

        Briefing created = service.create(submitted, null, COMMANDER);

        assertThat(created.getId()).isNotEqualTo(submitted.getId());
        assertThat(created.getCommander()).isEqualTo(COMMANDER_ID);
        assertThat(created.getTeam()).isEmpty();
        assertThat(created.isDeleted()).isFalse();
        assertThat(created.getCreated()).isEqualTo(NOW);
        HistoryEntry entry = savedEntry();
        assertThat(entry.getOwnerType()).isEqualTo(HistoryOwnerType.BRIEFING);
        assertThat(entry.getOwnerId()).isEqualTo(created.getId());
        assertThat(entry.getCreator()).isEqualTo(COMMANDER_ID);
        assertThat(entry.getData()).isEqualTo("Created briefing");
    }

    @Test
    void managersCreateBriefingsAlsoForUnpublishedMissions() {
        Briefing created = service.create(briefing(draft), "Planned by the judges.", JUDGE);

        assertThat(created.getCommander()).isEqualTo(JUDGE_ID);
        assertThat(savedEntry().getData()).isEqualTo("Planned by the judges.");
    }

    @Test
    void playersAndAnonymousCallersCreateNoBriefings() {
        assertThatThrownBy(() -> service.create(briefing(published), null, PLAYER_A))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.create(briefing(published), null, ANONYMOUS))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verify(persistence, never()).save(any());
    }

    @Test
    void createRejectsUnknownDeletedAndUnreadableMissions() {
        Mission deleted = mission(true, ALPHA).delete(CLOCK);
        missionStore.put(deleted.getId(), deleted);
        Briefing withoutMission = briefing(published).toBuilder().mission(null).build();
        Briefing ofUnknownMission = briefing(published).toBuilder().mission(UUID.randomUUID()).build();

        assertThat(violations(() -> service.create(withoutMission, null, COMMANDER)))
                .containsExactly(tuple("mission", Violation.REQUIRED));
        assertThat(violations(() -> service.create(ofUnknownMission, null, COMMANDER)))
                .containsExactly(tuple("mission", Violation.UNKNOWN_MISSION));
        assertThat(violations(() -> service.create(briefing(deleted), null, ORGA)))
                .containsExactly(tuple("mission", Violation.UNKNOWN_MISSION));
        assertThat(violations(() -> service.create(briefing(draft), null, COMMANDER)))
                .containsExactly(tuple("mission", Violation.UNKNOWN_MISSION));
        verify(persistence, never()).save(any());
    }

    @Test
    void aBriefingChoosesOnlyAMissionThatHasNotEndedAtTheDateOfTheBriefing() {
        // The mission starts ten days ago and lasts three months: it ends long after LATER.
        Briefing atTheEnd = briefing(published).toBuilder().date(published.getEnd()).build();
        Briefing beforeTheEnd = briefing(published).toBuilder().date(published.getEnd().minusMinutes(1)).build();

        assertThat(violations(() -> service.create(atTheEnd, null, COMMANDER)))
                .containsExactly(tuple("mission", Violation.MISSION_ENDED));
        assertThat(service.create(beforeTheEnd, null, COMMANDER).getDate()).isEqualTo(beforeTheEnd.getDate());
    }

    @Test
    void aBriefingWithoutDateGetsOnlyTheViolationOfThePolicy() {
        Briefing withoutDate = briefing(published).toBuilder().date(null).build();

        assertThat(violations(() -> service.create(withoutDate, null, COMMANDER)))
                .containsExactly(tuple("date", Violation.REQUIRED));
    }

    @Test
    void aChangedDateAfterTheEndOfTheMissionIsRejected() {
        Briefing stored = stored(briefing(published));
        Briefing changes = Briefing.builder().faction(ALPHA).date(published.getEnd().plusDays(1))
                .location("SYN location").build();

        assertThat(violations(() -> service.update(ALPHA, stored.getId(), changes, null, COMMANDER)))
                .containsExactly(tuple("mission", Violation.MISSION_ENDED));
        verify(persistence, never()).save(any());
    }

    @Test
    void createChecksTheFactionAgainstTheMission() {
        Mission withoutFaction = mission(true);
        Mission alphaAndDelta = mission(true, "syn-delta", ALPHA);

        assertThat(violations(() -> service.create(briefing(withoutFaction), null, COMMANDER)))
                .containsExactly(tuple("faction", Violation.MISSION_WITHOUT_FACTION));
        assertThat(violations(() -> service.create(briefing(published).toBuilder().faction(null).build(), null,
                COMMANDER))).containsExactly(tuple("faction", Violation.REQUIRED));
        assertThat(violations(() -> service.create(briefing(published).toBuilder().faction(" ").build(), null,
                COMMANDER))).containsExactly(tuple("faction", Violation.REQUIRED));
        assertThat(violations(() -> service.create(briefing(published).toBuilder().faction(UNKNOWN).build(), null,
                COMMANDER))).containsExactly(tuple("faction", Violation.UNKNOWN_FACTION));
        assertThatThrownBy(() -> service.create(briefing(alphaAndDelta).toBuilder().faction(BETA).build(), null,
                COMMANDER)).isInstanceOfSatisfying(InvalidBriefingException.class, exception -> {
                    assertThat(exception.violationCodes()).extracting(Violation::field, Violation::code)
                            .containsExactly(tuple("faction", Violation.FACTION_NOT_IN_MISSION));
                    assertThat(exception.violationCodes().getFirst().args()).containsExactly("syn-alpha, syn-delta");
                });
        assertThat(violations(() -> service.create(briefing(published), ServiceFixtures.tooLongEntry(), COMMANDER)))
                .containsExactly(tuple("historyEntry", Violation.LENGTH));
        verify(persistence, never()).save(any());
    }

    // ---- update ----

    @Test
    void theCommanderChangesTheDetailsOfTheBriefing() {
        Briefing stored = stored(briefing(published, participant(opA, ParticipationStatus.CONFIRMED)));
        Briefing changes = Briefing.builder().version(stored.getVersion()).faction(BETA).date(NOW)
                .location("SYN new location").commander(UUID.randomUUID()).commanderName("forged").build();

        Briefing updated = service.update(ALPHA, stored.getId(), changes, null, COMMANDER);

        assertThat(updated.getFaction()).isEqualTo(BETA);
        assertThat(updated.getDate()).isEqualTo(NOW);
        assertThat(updated.getLocation()).isEqualTo("SYN new location");
        assertThat(updated.getCommander()).isEqualTo(COMMANDER_ID);
        assertThat(updated.getTeam()).hasSize(1);
        assertThat(savedEntry().getData()).isEqualTo("Modified briefing");
    }

    @Test
    void aChangeOfTheFactionResetsConfirmationsOfOperativesOfOtherFactions() {
        Operative opC = known(operative(PLAYER_C_ID, ALPHA));
        UUID vanished = UUID.randomUUID();
        Briefing stored = stored(briefing(published, participant(opA, ParticipationStatus.CONFIRMED),
                participant(opB, ParticipationStatus.CONFIRMED), participant(opA2, ParticipationStatus.TENTATIVE),
                participant(opC, ParticipationStatus.DECLINED), OperativeParticipant.builder().operative(vanished)
                        .status(ParticipationStatus.CONFIRMED).build()));
        Briefing changes = Briefing.builder().faction(BETA).date(NOW).location("SYN location").build();

        Briefing updated = service.update(ALPHA, stored.getId(), changes, null, COMMANDER);

        assertThat(updated.getTeam()).extracting(OperativeParticipant::getOperative, OperativeParticipant::getStatus)
                .containsExactlyInAnyOrder(
                        tuple(opA.getId(), ParticipationStatus.TENTATIVE),
                        tuple(opB.getId(), ParticipationStatus.CONFIRMED),
                        tuple(opA2.getId(), ParticipationStatus.TENTATIVE),
                        tuple(opC.getId(), ParticipationStatus.DECLINED),
                        tuple(vanished, ParticipationStatus.CONFIRMED));
    }

    @Test
    void withoutAChangeOfTheFactionAllConfirmationsStay() {
        Briefing stored = stored(briefing(published, participant(opA, ParticipationStatus.CONFIRMED),
                participant(opB, ParticipationStatus.CONFIRMED)));
        Briefing changes = Briefing.builder().faction(ALPHA).date(NOW).location("SYN other location").build();

        Briefing updated = service.update(ALPHA, stored.getId(), changes, null, COMMANDER);

        assertThat(updated.getTeam()).extracting(OperativeParticipant::getStatus)
                .containsOnly(ParticipationStatus.CONFIRMED);
        verify(operatives, never()).findByIds(any());
    }

    @Test
    void managersChangeBriefingsWithoutVersionAlsoWhenTheMissionIsGone() {
        Mission vanished = mission(true, ALPHA);
        Briefing stored = stored(briefing(vanished));
        missionStore.remove(vanished.getId());
        Briefing changes = Briefing.builder().faction(UNKNOWN).date(NOW).location("SYN location").build();

        assertThat(service.update(null, stored.getId(), changes, "Moved.", ORGA).getFaction()).isEqualTo(UNKNOWN);
        assertThat(savedEntry().getData()).isEqualTo("Moved.");
    }

    @Test
    void updateDetectsConcurrentChangesAndInvalidData() {
        Briefing stored = stored(briefing(draft));
        Briefing outdated = Briefing.builder().version(stored.getVersion() - 1).faction(ALPHA).date(NOW)
                .location("SYN location").build();
        Briefing foreignFaction = Briefing.builder().faction(BETA).date(NOW).location("SYN location").build();

        assertThatThrownBy(() -> service.update(ALPHA, stored.getId(), outdated, null, COMMANDER))
                .isInstanceOfSatisfying(ConcurrentChangeException.class, exception -> {
                    assertThat(exception.getType()).isEqualTo(HistoryOwnerType.BRIEFING);
                    assertThat(exception.getId()).isEqualTo(stored.getId());
                });
        assertThat(violations(() -> service.update(ALPHA, stored.getId(), foreignFaction, null, COMMANDER)))
                .containsExactly(tuple("faction", Violation.FACTION_NOT_IN_MISSION));
        verify(persistence, never()).save(any());
    }

    @Test
    void updateIsDeniedToOtherCommandersAndNotFoundForMissingBriefings() {
        Briefing stored = stored(briefing(published));
        Briefing deleted = stored(briefing(published).delete(CLOCK));
        Briefing changes = Briefing.builder().faction(ALPHA).date(NOW).location("SYN location").build();

        assertThatThrownBy(() -> service.update(ALPHA, stored.getId(), changes, null, OTHER_COMMANDER))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.update(ALPHA, stored.getId(), changes, null, PLAYER_A))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.update(BETA, stored.getId(), changes, null, COMMANDER))
                .isInstanceOf(BriefingNotFoundException.class);
        assertThatThrownBy(() -> service.update(ALPHA, deleted.getId(), changes, null, COMMANDER))
                .isInstanceOf(BriefingNotFoundException.class);
        verify(persistence, never()).save(any());
    }

    // ---- delete and restore ----

    @Test
    void theCommanderDeletesAndRestoresTheBriefing() {
        Briefing stored = stored(briefing(published));

        service.delete(ALPHA, stored.getId(), COMMANDER);

        ArgumentCaptor<Briefing> briefing = ArgumentCaptor.forClass(Briefing.class);
        ArgumentCaptor<HistoryEntry> entry = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence).save(briefing.capture());
        verify(historyPersistence).append(entry.capture());
        assertThat(briefing.getValue().getDeleted()).isEqualTo(NOW);
        assertThat(entry.getValue().getData()).isEqualTo("Deleted briefing");
        assertThat(entry.getValue().getOwnerId()).isEqualTo(stored.getId());

        stored(briefing.getValue());
        Briefing restored = service.restore(ALPHA, stored.getId(), ADMIN);
        assertThat(restored.isDeleted()).isFalse();
        ArgumentCaptor<HistoryEntry> entries = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence, org.mockito.Mockito.times(2)).save(eq(restored));
        verify(historyPersistence, org.mockito.Mockito.times(2)).append(entries.capture());
        assertThat(entries.getAllValues().getLast().getData()).isEqualTo("Restored briefing");
        assertThat(entries.getAllValues().getLast().getCreator()).isEqualTo(ADMIN_ID);
    }

    @Test
    void deleteAndRestoreDoNothingTwiceAndDenyOtherUsers() {
        Briefing active = stored(briefing(published));
        Briefing deleted = stored(briefing(published).delete(CLOCK));

        service.delete(ALPHA, deleted.getId(), COMMANDER);
        service.delete(ALPHA, UUID.randomUUID(), PLAYER_A);
        assertThat(service.restore(ALPHA, active.getId(), COMMANDER)).isSameAs(active);
        verify(persistence, never()).save(any());

        assertThatThrownBy(() -> service.delete(ALPHA, active.getId(), OTHER_COMMANDER))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.restore(ALPHA, deleted.getId(), PLAYER_A))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.restore(BETA, deleted.getId(), ORGA))
                .isInstanceOf(BriefingNotFoundException.class);
        verify(persistence, never()).save(any());
    }

    // ---- register ----

    @Test
    void aHandlerRegistersTheirOperativeTentatively() {
        Briefing stored = stored(briefing(published));

        Briefing result = service.register(ALPHA, stored.getId(), opA.getId(), PLAYER_A);

        assertThat(result.participant(opA.getId())).get().extracting(OperativeParticipant::getStatus)
                .isEqualTo(ParticipationStatus.TENTATIVE);
        HistoryEntry entry = savedEntry();
        assertThat(entry.getOwnerType()).isEqualTo(HistoryOwnerType.BRIEFING);
        assertThat(entry.getOwnerId()).isEqualTo(stored.getId());
        assertThat(entry.getCreator()).isEqualTo(PLAYER_A_ID);
        assertThat(entry.getData()).isEqualTo("Registered operative " + opA.getId());
    }

    @Test
    void operativesOfOtherFactionsAreRegisteredTentativelyToo() {
        Briefing stored = stored(briefing(published));

        Briefing result = service.register(ALPHA, stored.getId(), opB.getId(), PLAYER_B);

        assertThat(result.participant(opB.getId())).get().extracting(OperativeParticipant::getStatus)
                .isEqualTo(ParticipationStatus.TENTATIVE);
    }

    @Test
    void handlersSeeAndRegisterOnlyForBriefingsOfPublishedMissions() {
        Briefing hidden = stored(briefing(draft));

        assertThatThrownBy(() -> service.register(ALPHA, hidden.getId(), opA.getId(), PLAYER_A))
                .isInstanceOf(BriefingNotFoundException.class);
        verify(persistence, never()).save(any());

        Briefing result = service.register(ALPHA, hidden.getId(), opA.getId(), COMMANDER);
        assertThat(result.participant(opA.getId())).isPresent();
        assertThat(savedEntry().getCreator()).isEqualTo(COMMANDER_ID);
    }

    @Test
    void registrationNeedsTheHandlerAnActiveOperativeAndAnActiveBriefing() {
        Briefing stored = stored(briefing(published));
        Briefing deleted = stored(briefing(published).delete(CLOCK));
        Operative retired = known(operative(PLAYER_A_ID, ALPHA).retire(CLOCK));

        assertThatThrownBy(() -> service.register(ALPHA, stored.getId(), opB.getId(), PLAYER_A))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.register(ALPHA, stored.getId(), UUID.randomUUID(), PLAYER_A))
                .isInstanceOf(OperativeNotFoundException.class);
        assertThat(violations(() -> service.register(ALPHA, stored.getId(), retired.getId(), PLAYER_A)))
                .containsExactly(tuple("operative", Violation.RETIRED));
        assertThatThrownBy(() -> service.register(ALPHA, deleted.getId(), opA.getId(), PLAYER_A))
                .isInstanceOf(BriefingNotFoundException.class);
        verify(persistence, never()).save(any());
    }

    @Test
    void registeringTwiceChangesNothing() {
        Briefing tentative = stored(briefing(published, participant(opA, ParticipationStatus.TENTATIVE)));
        Briefing confirmed = stored(briefing(published, participant(opA, ParticipationStatus.CONFIRMED)));

        assertThat(service.register(ALPHA, tentative.getId(), opA.getId(), PLAYER_A)).isSameAs(tentative);
        assertThat(service.register(ALPHA, confirmed.getId(), opA.getId(), PLAYER_A)).isSameAs(confirmed);
        verify(persistence, never()).save(any());
    }

    @Test
    void aDeclinedRegistrationBlocksTheHandlerButNotTheCommander() {
        Briefing declined = stored(briefing(published, participant(opA, ParticipationStatus.DECLINED)));

        assertThat(violations(() -> service.register(ALPHA, declined.getId(), opA.getId(), PLAYER_A)))
                .containsExactly(tuple("operative", Violation.REGISTRATION_BLOCKED));
        verify(persistence, never()).save(any());

        Briefing result = service.register(ALPHA, declined.getId(), opA.getId(), COMMANDER);
        assertThat(result.participant(opA.getId())).get().extracting(OperativeParticipant::getStatus)
                .isEqualTo(ParticipationStatus.TENTATIVE);
    }

    // ---- confirm and decline ----

    @Test
    void theCommanderAndTheManagersConfirmRegistrationsOfTheOwnFaction() {
        Briefing stored = stored(briefing(published, participant(opA, ParticipationStatus.TENTATIVE)));

        Briefing confirmed = service.confirm(ALPHA, stored.getId(), opA.getId(), false, COMMANDER);
        Briefing byJudge = service.confirm(ALPHA, stored.getId(), opA.getId(), false, JUDGE);

        assertThat(confirmed.participant(opA.getId())).get().extracting(OperativeParticipant::getStatus)
                .isEqualTo(ParticipationStatus.CONFIRMED);
        assertThat(byJudge.participant(opA.getId())).get().extracting(OperativeParticipant::getStatus)
                .isEqualTo(ParticipationStatus.CONFIRMED);
        ArgumentCaptor<HistoryEntry> entries = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence, org.mockito.Mockito.times(2)).save(any());
        verify(historyPersistence, org.mockito.Mockito.atLeastOnce()).append(entries.capture());
        // The entries of the operative and of the profile come with the entry of the briefing: only the latter here.
        assertThat(entries.getAllValues()).filteredOn(entry -> entry.getOwnerType() == HistoryOwnerType.BRIEFING)
                .extracting(HistoryEntry::getData, HistoryEntry::getCreator)
                .containsExactly(tuple("Confirmed operative " + opA.getId(), COMMANDER_ID),
                        tuple("Confirmed operative " + opA.getId(), JUDGE_ID));
        assertThatThrownBy(() -> service.confirm(ALPHA, stored.getId(), opA.getId(), false, PLAYER_A))
                .isInstanceOf(OperativeAccessDeniedException.class);
    }

    @Test
    void onlyTheCommanderConfirmsOperativesOfOtherFactionsAndOnlyExplicitly() {
        Briefing stored = stored(briefing(published, participant(opB, ParticipationStatus.TENTATIVE)));

        assertThatThrownBy(() -> service.confirm(ALPHA, stored.getId(), opB.getId(), true, ORGA))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.confirm(ALPHA, stored.getId(), opB.getId(), false, COMMANDER))
                .isInstanceOfSatisfying(InvalidBriefingException.class, exception -> {
                    assertThat(exception.violationCodes()).extracting(Violation::field, Violation::code)
                            .containsExactly(tuple("operative", Violation.FACTION_MISMATCH));
                    assertThat(exception.violationCodes().getFirst().args()).containsExactly(BETA, ALPHA);
                });
        verify(persistence, never()).save(any());

        Briefing confirmed = service.confirm(ALPHA, stored.getId(), opB.getId(), true, COMMANDER);
        assertThat(confirmed.participant(opB.getId())).get().extracting(OperativeParticipant::getStatus)
                .isEqualTo(ParticipationStatus.CONFIRMED);
    }

    @Test
    void confirmingTwiceOrAnUnregisteredOperativeChangesNothing() {
        Briefing stored = stored(briefing(published, participant(opA, ParticipationStatus.CONFIRMED),
                OperativeParticipant.tentative(UUID.randomUUID())));
        UUID vanished = stored.getTeam().stream().map(OperativeParticipant::getOperative)
                .filter(id -> !id.equals(opA.getId())).findFirst().orElseThrow();

        assertThat(service.confirm(ALPHA, stored.getId(), opA.getId(), false, COMMANDER)).isSameAs(stored);
        assertThat(violations(() -> service.confirm(ALPHA, stored.getId(), opB.getId(), true, COMMANDER)))
                .containsExactly(tuple("operative", Violation.NOT_A_PARTICIPANT));
        assertThatThrownBy(() -> service.confirm(ALPHA, stored.getId(), vanished, false, COMMANDER))
                .isInstanceOf(OperativeNotFoundException.class);
        verify(persistence, never()).save(any());
    }

    @Test
    void theCommanderDeclinesRegistrations() {
        Briefing stored = stored(briefing(published, participant(opA, ParticipationStatus.CONFIRMED)));
        Briefing declined = stored(briefing(published, participant(opA, ParticipationStatus.DECLINED)));

        Briefing result = service.decline(ALPHA, stored.getId(), opA.getId(), COMMANDER);

        assertThat(result.participant(opA.getId())).get().extracting(OperativeParticipant::getStatus)
                .isEqualTo(ParticipationStatus.DECLINED);
        assertThat(savedEntry().getData()).isEqualTo("Declined operative " + opA.getId());
        assertThat(service.decline(ALPHA, declined.getId(), opA.getId(), COMMANDER)).isSameAs(declined);
        assertThatThrownBy(() -> service.decline(ALPHA, stored.getId(), opA.getId(), PLAYER_A))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThat(violations(() -> service.decline(ALPHA, stored.getId(), opB.getId(), COMMANDER)))
                .containsExactly(tuple("operative", Violation.NOT_A_PARTICIPANT));
    }

    @Test
    void anOwnerWhoDeclinesTheLastRegistrationNoLongerSeesTheCommander() {
        Briefing waiting = stored(briefing(published,
                OperativeParticipant.registered(opA.getId(), false, false)));
        Briefing declined = stored(briefing(published, OperativeParticipant.tentative(opA.getId()).declined()));
        Briefing kept = stored(briefing(published, OperativeParticipant.registered(opA.getId(), false, false),
                participant(opA2, ParticipationStatus.CONFIRMED)));

        assertThat(service.decline(ALPHA, waiting.getId(), opA.getId(), PLAYER_A).getCommander()).isNull();
        assertThat(service.decline(ALPHA, declined.getId(), opA.getId(), PLAYER_A).getCommander()).isNull();
        assertThat(service.decline(ALPHA, kept.getId(), opA.getId(), PLAYER_A).getCommander())
                .isEqualTo(COMMANDER_ID);
    }

    // ---- unregister ----

    @Test
    void aHandlerWithoutAnotherOperativeNoLongerSeesTheCommanderAfterUnregistering() {
        Briefing stored = stored(briefing(published, participant(opA, ParticipationStatus.TENTATIVE)));

        Briefing result = service.unregister(ALPHA, stored.getId(), opA.getId(), PLAYER_A);

        assertThat(result.getTeam()).isEmpty();
        assertThat(result.getCommander()).isNull();
        HistoryEntry entry = savedEntry();
        assertThat(entry.getData()).isEqualTo("Unregistered operative " + opA.getId());
        assertThat(entry.getCreator()).isEqualTo(PLAYER_A_ID);
    }

    @Test
    void aHandlerWithAnotherOperativeStillSeesTheCommander() {
        Briefing stored = stored(briefing(published, participant(opA, ParticipationStatus.TENTATIVE),
                participant(opA2, ParticipationStatus.CONFIRMED)));

        Briefing result = service.unregister(ALPHA, stored.getId(), opA.getId(), PLAYER_A);

        assertThat(result.getTeam()).extracting(OperativeParticipant::getOperative).containsExactly(opA2.getId());
        assertThat(result.getCommander()).isEqualTo(COMMANDER_ID);
    }

    @Test
    void onlyTheCommanderRemovesADeclinedRegistration() {
        Briefing declined = stored(briefing(published, participant(opA, ParticipationStatus.DECLINED)));

        assertThat(violations(() -> service.unregister(ALPHA, declined.getId(), opA.getId(), PLAYER_A)))
                .containsExactly(tuple("operative", Violation.REGISTRATION_BLOCKED));
        assertThatThrownBy(() -> service.unregister(ALPHA, declined.getId(), opA.getId(), PLAYER_B))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThat(violations(() -> service.unregister(ALPHA, declined.getId(), opB.getId(), COMMANDER)))
                .containsExactly(tuple("operative", Violation.NOT_A_PARTICIPANT));
        verify(persistence, never()).save(any());

        Briefing result = service.unregister(ALPHA, declined.getId(), opA.getId(), COMMANDER);
        assertThat(result.getTeam()).isEmpty();
        assertThat(result.getCommander()).isEqualTo(COMMANDER_ID);
    }

    // ---- places ----

    @Test
    void aFullBriefingTakesNoRegistrationButKeepsExistingOnes() {
        Briefing full = stored(briefing(published, participant(opA2, ParticipationStatus.CONFIRMED),
                participant(opB, ParticipationStatus.TENTATIVE)).toBuilder().maxOperatives(1).build());

        assertThat(violations(() -> service.register(ALPHA, full.getId(), opA.getId(), PLAYER_A)))
                .containsExactly(tuple("operative", Violation.BRIEFING_FULL));
        assertThat(violations(() -> service.register(ALPHA, full.getId(), opA.getId(), COMMANDER)))
                .containsExactly(tuple("operative", Violation.BRIEFING_FULL));
        assertThat(service.register(ALPHA, full.getId(), opB.getId(), PLAYER_B)).isSameAs(full);
        assertThat(service.mayRegister(ALPHA, full.getId(), opA.getId(), PLAYER_A)).isFalse();
        verify(persistence, never()).save(any());
    }

    @Test
    void reservedPlacesAreNoOpenPlacesForRegistrations() {
        Briefing reserved = stored(briefing(published).toBuilder().maxOperatives(2).reservedPlaces(2).build());

        assertThat(violations(() -> service.register(ALPHA, reserved.getId(), opA.getId(), PLAYER_A)))
                .containsExactly(tuple("operative", Violation.BRIEFING_FULL));
        assertThat(service.mayRegister(ALPHA, reserved.getId(), opA.getId(), PLAYER_A)).isFalse();
    }

    @Test
    void aFullBriefingTakesNoNewConfirmationButAConfirmedRegistrationStays() {
        Briefing full = stored(briefing(published, participant(opA2, ParticipationStatus.CONFIRMED),
                participant(opA, ParticipationStatus.TENTATIVE)).toBuilder().maxOperatives(2).reservedPlaces(1)
                .build());

        assertThat(violations(() -> service.confirm(ALPHA, full.getId(), opA.getId(), false, COMMANDER)))
                .containsExactly(tuple("operative", Violation.BRIEFING_FULL));
        assertThat(service.confirm(ALPHA, full.getId(), opA2.getId(), false, COMMANDER)).isSameAs(full);
        verify(persistence, never()).save(any());
    }

    @Test
    void theLastOpenPlaceIsTakenByOneConfirmation() {
        Briefing stored = stored(briefing(published, participant(opA, ParticipationStatus.TENTATIVE))
                .toBuilder().maxOperatives(1).build());

        Briefing confirmed = service.confirm(ALPHA, stored.getId(), opA.getId(), false, COMMANDER);

        assertThat(confirmed.isFull()).isTrue();
        assertThat(confirmed.openPlaces()).isZero();
    }

    @Test
    void theCommanderAddsAnOperativeToAReservedPlace() {
        // the owner registered opA, so the add (the consent of the commander) confirms it
        Briefing stored = stored(briefing(published, participant(opA2, ParticipationStatus.CONFIRMED),
                participant(opA, ParticipationStatus.TENTATIVE)).toBuilder().maxOperatives(2).reservedPlaces(1).build());

        Briefing result = service.add(ALPHA, stored.getId(), opA.getId(), false, COMMANDER);

        assertThat(result.participant(opA.getId())).get().extracting(OperativeParticipant::getStatus)
                .isEqualTo(ParticipationStatus.CONFIRMED);
        assertThat(result.getReservedPlaces()).isZero();
        assertThat(result.confirmedCount()).isEqualTo(2);
        HistoryEntry entry = savedEntry();
        assertThat(entry.getData()).isEqualTo("Added operative " + opA.getId());
        assertThat(entry.getCreator()).isEqualTo(COMMANDER_ID);
    }

    @Test
    void editorsAddOperativesToOpenPlacesAndConfirmTentativeOrDeclinedRegistrations() {
        Briefing tentative = stored(briefing(published, participant(opA, ParticipationStatus.TENTATIVE)));
        Briefing declined = stored(briefing(published, participant(opA, ParticipationStatus.DECLINED)));

        Briefing byJudge = service.add(ALPHA, tentative.getId(), opA.getId(), false, JUDGE);
        Briefing byCommander = service.add(ALPHA, declined.getId(), opA.getId(), false, COMMANDER);

        assertThat(byJudge.getTeam()).hasSize(1);
        assertThat(byJudge.participant(opA.getId())).get().extracting(OperativeParticipant::getStatus)
                .isEqualTo(ParticipationStatus.CONFIRMED);
        assertThat(byJudge.getReservedPlaces()).isZero();
        assertThat(byJudge.openPlaces()).isEqualTo(4);
        // a declined registration does not count: the add of the commander starts a new one, which waits for the owner
        assertThat(byCommander.getTeam()).hasSize(1);
        assertThat(byCommander.participant(opA.getId())).get()
                .extracting(OperativeParticipant::getStatus, OperativeParticipant::isOwnerConsent,
                        OperativeParticipant::isCommanderConsent)
                .containsExactly(ParticipationStatus.TENTATIVE, false, true);
        assertThat(byCommander.openPlaces()).isEqualTo(5);
    }

    @Test
    void noOperativeIsAddedBeyondTheOpenAndReservedPlaces() {
        Briefing full = stored(briefing(published, participant(opA2, ParticipationStatus.CONFIRMED))
                .toBuilder().maxOperatives(1).build());
        Briefing taken = stored(briefing(published, participant(opA, ParticipationStatus.CONFIRMED))
                .toBuilder().maxOperatives(1).build());

        assertThat(violations(() -> service.add(ALPHA, full.getId(), opA.getId(), false, COMMANDER)))
                .containsExactly(tuple("operative", Violation.BRIEFING_FULL));
        assertThat(service.add(ALPHA, taken.getId(), opA.getId(), false, COMMANDER)).as("takes part already")
                .isSameAs(taken);
        verify(persistence, never()).save(any());
    }

    @Test
    void onlyEditorsAddOperativesAndOnlyTheCommanderOperativesOfOtherFactions() {
        Briefing stored = stored(briefing(published).toBuilder().reservedPlaces(1).build());
        Briefing deleted = stored(briefing(published).delete(CLOCK));
        Operative retired = known(operative(PLAYER_A_ID, ALPHA).retire(CLOCK));

        assertThatThrownBy(() -> service.add(ALPHA, stored.getId(), opA.getId(), false, PLAYER_A))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.add(ALPHA, stored.getId(), opA.getId(), false, OTHER_COMMANDER))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.add(ALPHA, stored.getId(), opB.getId(), false, ORGA))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.add(ALPHA, stored.getId(), UUID.randomUUID(), false, COMMANDER))
                .isInstanceOf(OperativeNotFoundException.class);
        assertThatThrownBy(() -> service.add(ALPHA, deleted.getId(), opA.getId(), false, COMMANDER))
                .isInstanceOf(BriefingNotFoundException.class);
        assertThatThrownBy(() -> service.add(BETA, stored.getId(), opA.getId(), false, COMMANDER))
                .isInstanceOf(BriefingNotFoundException.class);
        assertThat(violations(() -> service.add(ALPHA, stored.getId(), retired.getId(), false, COMMANDER)))
                .containsExactly(tuple("operative", Violation.RETIRED));
        verify(persistence, never()).save(any());

        // Adapted with the approval of the user (2026-12-23): across factions the add needs the acknowledgement of
        // the mismatch; with it, the add is the consent of the commander, and the owner of opB still consents.
        assertThat(violations(() -> service.add(ALPHA, stored.getId(), opB.getId(), false, COMMANDER)))
                .containsExactly(tuple("operative", Violation.FACTION_MISMATCH));
        verify(persistence, never()).save(any());
        Briefing crossFaction = service.add(ALPHA, stored.getId(), opB.getId(), true, COMMANDER);
        assertThat(crossFaction.participant(opB.getId())).get()
                .extracting(OperativeParticipant::getStatus, OperativeParticipant::isCommanderConsent)
                .containsExactly(ParticipationStatus.TENTATIVE, true);
    }

    @Test
    void theAddableOperativesAreTheActiveOnesOfTheFactionWithoutConfirmation() {
        List<Operative> faction = new java.util.ArrayList<>();
        for (int index = 0; index < 150; index++) {
            faction.add(operative(UUID.randomUUID(), ALPHA));
        }
        faction.sort(Comparator.comparing(Operative::getName).thenComparing(Operative::getId));
        when(operatives.search(eq(ALPHA), eq(OperativeFilter.all()), any())).thenAnswer(call -> {
            PageRequest request = call.getArgument(2);
            int from = Math.min(request.page() * request.size(), faction.size());
            int to = Math.min(from + request.size(), faction.size());
            return new Page<>(faction.subList(from, to), request.page(), request.size(), faction.size());
        });
        Briefing briefing = stored(briefing(published,
                participant(faction.get(0), ParticipationStatus.CONFIRMED),
                participant(faction.get(1), ParticipationStatus.TENTATIVE),
                participant(faction.get(120), ParticipationStatus.CONFIRMED)));

        assertThat(service.addableOperatives(briefing.getId(), ALPHA, COMMANDER)).hasSize(148);
        assertThat(service.addableOperatives(briefing.getId(), null, ADMIN)).hasSize(148);
    }

    @Test
    void onlyEditorsGetTheAddableOperativesOfActiveBriefings() {
        Briefing briefing = stored(briefing(published));
        Briefing deleted = stored(briefing(published).delete(CLOCK));

        assertThat(service.addableOperatives(briefing.getId(), ALPHA, PLAYER_A)).isEmpty();
        assertThat(service.addableOperatives(briefing.getId(), ALPHA, ANONYMOUS)).isEmpty();
        assertThat(service.addableOperatives(briefing.getId(), BETA, COMMANDER)).isEmpty();
        assertThat(service.addableOperatives(deleted.getId(), ALPHA, COMMANDER)).isEmpty();
        assertThat(service.addableOperatives(UUID.randomUUID(), ALPHA, COMMANDER)).isEmpty();
        verify(operatives, never()).search(any(), any(), any());
    }

    // ---- helpers ----

    private UUID commanderSeenBy(final Briefing briefing, final OperativeCaller caller) {
        return service.findByIdForRequest(briefing.getId(), ALPHA, false, caller).orElseThrow().getCommander();
    }

    private OutcomeLevel successSeenBy(final Operative operative, final OperativeCaller caller) {
        return service.briefingsOfOperative(operative.getId(), ALPHA, false, PAGE, caller).content().getFirst()
                .success();
    }

    private static List<org.assertj.core.groups.Tuple> violations(final Runnable call) {
        try {
            call.run();
        } catch (InvalidBriefingException exception) {
            return exception.violationCodes().stream().map(v -> tuple(v.field(), v.code())).toList();
        }
        throw new AssertionError("InvalidBriefingException expected");
    }

    private HistoryEntry savedEntry() {
        ArgumentCaptor<HistoryEntry> entry = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence).save(any());
        verify(historyPersistence, org.mockito.Mockito.atLeastOnce()).append(entry.capture());
        // A change of a registration also writes entries of the operative and of the profile; this is the one of the
        // briefing, the entry that the persistence port received with the change before ADR-053.
        return entry.getAllValues().stream().filter(found -> found.getOwnerType() == HistoryOwnerType.BRIEFING)
                .findFirst().orElseThrow();
    }

    private Operative known(final Operative operative) {
        operativeStore.put(operative.getId(), operative);
        return operative;
    }

    private Briefing stored(final Briefing briefing) {
        briefingStore.put(briefing.getId(), briefing);
        return briefing;
    }

    private Mission mission(final boolean isPublished, final String... factions) {
        Mission mission = Mission.builder()
                .id(UUID.randomUUID())
                .version(1)
                .name("SYN Mission")
                .published(isPublished)
                .start(EARLIER)
                .factions(List.of(factions))
                .build();
        missionStore.put(mission.getId(), mission);
        return mission;
    }

    private static OperativeParticipant participant(final Operative operative, final ParticipationStatus status) {
        return OperativeParticipant.builder().operative(operative.getId()).status(status).build();
    }

    private static Briefing briefing(final Mission mission, final OperativeParticipant... team) {
        return Briefing.builder()
                .id(UUID.randomUUID())
                .version(2)
                .created(EARLIER)
                .modified(EARLIER)
                .mission(mission.getId())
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
                .briefing(briefing.getId())
                .success(OutcomeLevel.SUCCESS)
                .description("SYN debrief")
                .team(List.of(team))
                .build();
    }
}
