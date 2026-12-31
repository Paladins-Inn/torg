/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.BriefingNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.BriefingQuery;
import de.paladinsinn.torg.dcis.application.port.in.HandlerEntry;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.InvalidBriefingException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.BriefingHandlerBlockPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.BriefingPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.domain.event.BriefingEvent;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.EventHistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.BriefingHandlerBlock;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeParticipant;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ADMIN;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ALPHA;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.CLOCK;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.COMMANDER;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.COMMANDER_ID;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.EARLIER;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.JUDGE;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.LATER;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ORGA;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.PLAYER_A;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.PLAYER_A_ID;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.PLAYER_B_ID;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.operative;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The handler blocks of a briefing (ADR-056): the commander, a judge, or an admin blocks and unblocks a handler, a block
 * removes the registrations of the operatives of the handler except the declined ones, and every change writes a
 * {@code private} history entry of the briefing. The page never names a profile that the caller may not see.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BriefingHandlerBlockServiceTest {
    private static final UUID HIDDEN_ID = UUID.fromString("00000000-0000-4000-8000-000000000c01");
    private static final UUID STRANGER_ID = UUID.fromString("00000000-0000-4000-8000-000000000c02");

    @Mock
    private BriefingQuery briefings;
    @Mock
    private BriefingPersistencePort persistence;
    @Mock
    private BriefingHandlerBlockPersistencePort blocks;
    @Mock
    private OperativePersistencePort operatives;
    @Mock
    private UserProfilePersistencePort profiles;

    private final Map<UUID, Operative> operativeStore = new HashMap<>();
    private final Map<UUID, UserProfile> profileStore = new HashMap<>();
    private final List<BriefingHandlerBlock> stored = new ArrayList<>();
    private final ArbitrationFixtures.RecordingEvents events = new ArbitrationFixtures.RecordingEvents();

    private BriefingHandlerBlockService service;
    private Briefing briefing;
    private Operative opA;
    private Operative opDeclined;
    private Operative opHidden;
    private Operative opOfCommander;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        service = new BriefingHandlerBlockService(briefings, persistence, blocks, operatives, profiles, events, CLOCK);
        opA = known(operative(PLAYER_A_ID, ALPHA));
        opDeclined = known(operative(PLAYER_A_ID, ALPHA).toBuilder().name("SYN Declined").build());
        opHidden = known(operative(HIDDEN_ID, ALPHA));
        opOfCommander = known(operative(COMMANDER_ID, ALPHA));
        Operative gone = operative(PLAYER_B_ID, ALPHA);
        briefing = Briefing.builder().id(UUID.randomUUID()).version(1).created(EARLIER).modified(EARLIER)
                .mission(UUID.randomUUID()).faction(ALPHA).commander(COMMANDER_ID).date(LATER).location("SYN")
                .maxOperatives(5).reservedPlaces(0)
                .team(List.of(OperativeParticipant.registered(opA.getId(), true, true),
                        OperativeParticipant.registered(opDeclined.getId(), true, false).declined(),
                        OperativeParticipant.registered(opHidden.getId(), true, false),
                        OperativeParticipant.registered(opOfCommander.getId(), true, true),
                        OperativeParticipant.registered(gone.getId(), true, false)))
                .build();
        profile(PLAYER_A_ID, true);
        profile(HIDDEN_ID, false);
        profile(STRANGER_ID, false);
        profile(COMMANDER_ID, true);

        when(briefings.findByIdForRequest(eq(briefing.getId()), any(), anyBoolean(), any()))
                .thenReturn(Optional.of(briefing));
        when(persistence.findById(briefing.getId())).thenReturn(Optional.of(briefing));
        when(persistence.save(any())).thenAnswer(call -> call.getArgument(0));
        when(operatives.findByIds(any())).thenAnswer(call -> ((Collection<UUID>) call.getArgument(0)).stream()
                .map(operativeStore::get).filter(Objects::nonNull).toList());
        when(profiles.findById(any())).thenAnswer(call -> Optional.ofNullable(profileStore.get(call.getArgument(0))));
        when(profiles.findAllById(anyCollection())).thenAnswer(call -> ((Collection<UUID>) call.getArgument(0))
                .stream().map(profileStore::get).filter(Objects::nonNull).toList());
        when(blocks.findByBriefing(briefing.getId())).thenAnswer(call -> List.copyOf(stored));
        when(blocks.save(any())).thenAnswer(call -> {
            BriefingHandlerBlock block = call.getArgument(0);
            if (stored.stream().anyMatch(found -> found.handler().equals(block.handler()))) {
                return false;
            }
            stored.add(block);
            return true;
        });
        when(blocks.delete(eq(briefing.getId()), any())).thenAnswer(call ->
                stored.removeIf(found -> found.handler().equals(call.getArgument(1))));
    }

    @Test
    void theCommanderBlocksAHandlerAndTheRegistrationsGoExceptTheDeclinedOne() {
        List<HandlerEntry> result = service.block(ALPHA, briefing.getId(), PLAYER_A_ID, COMMANDER);

        assertThat(result).singleElement().satisfies(entry -> {
            assertThat(entry.id()).isEqualTo(PLAYER_A_ID);
            assertThat(entry.name()).isEqualTo("SYN " + PLAYER_A_ID);
            assertThat(entry.operatives()).containsExactly("SYN Declined", opA.getName());
        });
        assertThat(stored).singleElement().satisfies(block -> {
            assertThat(block.blockedBy()).isEqualTo(COMMANDER_ID);
            assertThat(block.created()).isEqualTo(ServiceFixtures.NOW);
        });
        BriefingEvent removal = (BriefingEvent) events.history.get(0);
        assertThat(removal.change()).isEqualTo(DcisChange.REGISTRATION_CHANGED);
        assertThat(removal.briefing().participant(opA.getId())).isEmpty();
        assertThat(removal.briefing().participant(opDeclined.getId()).orElseThrow().getStatus())
                .isEqualTo(ParticipationStatus.DECLINED);
        assertThat(removal.history().entries()).extracting(EventHistoryEntry::textKey)
                .contains(HistoryAction.UNREGISTERED.key());
        BriefingEvent noted = (BriefingEvent) events.history.get(1);
        assertThat(noted.change()).isEqualTo(DcisChange.NOTED);
        assertThat(noted.history().entries()).singleElement().satisfies(entry -> {
            assertThat(entry.textKey()).isEqualTo(HistoryAction.HANDLER_BLOCKED.key());
            assertThat(entry.visibility()).isEqualTo(HistoryType.PRIVATE);
            assertThat(entry.ownerType()).isEqualTo(HistoryOwnerType.BRIEFING);
            assertThat(entry.arguments()).containsExactly(HistoryOwnerType.BRIEFING, PLAYER_A_ID);
        });
    }

    @Test
    void aSecondBlockChangesNothing() {
        service.block(ALPHA, briefing.getId(), PLAYER_A_ID, JUDGE);
        events.history.clear();

        service.block(ALPHA, briefing.getId(), PLAYER_A_ID, JUDGE);

        assertThat(events.history).isEmpty();
        assertThat(stored).hasSize(1);
    }

    @Test
    void aBlockWithoutRegistrationsWritesOnlyTheHistoryEntry() {
        service.block(ALPHA, briefing.getId(), STRANGER_ID, ADMIN);

        assertThat(events.history).singleElement().extracting(event -> event.change()).isEqualTo(DcisChange.NOTED);
        verify(persistence, never()).save(any());
    }

    @Test
    void theHandlerIsKnownToTheCaller() {
        assertBlockRefused(STRANGER_ID, COMMANDER, Violation.UNKNOWN_HANDLER);
        assertBlockRefused(UUID.randomUUID(), ADMIN, Violation.UNKNOWN_HANDLER);
        assertBlockRefused(null, ADMIN, Violation.UNKNOWN_HANDLER);
        assertBlockRefused(COMMANDER_ID, ADMIN, Violation.HANDLER_IS_COMMANDER);

        // The owner of a registered operative is known, also with a hidden profile; a blocked handler stays known.
        service.block(ALPHA, briefing.getId(), HIDDEN_ID, COMMANDER);
        briefing = briefing.withoutParticipant(opHidden.getId(), CLOCK);
        when(persistence.findById(briefing.getId())).thenReturn(Optional.of(briefing));
        assertThat(service.block(ALPHA, briefing.getId(), HIDDEN_ID, COMMANDER)).extracting(HandlerEntry::id)
                .containsExactly(HIDDEN_ID);
    }

    @Test
    void theListsNameOnlyProfilesTheCallerSeesAndOfferNeitherTheCommanderNorTheBlocked() {
        stored.add(new BriefingHandlerBlock(briefing.getId(), STRANGER_ID, COMMANDER_ID, EARLIER));
        stored.add(new BriefingHandlerBlock(briefing.getId(), PLAYER_B_ID, null, EARLIER));

        assertThat(service.blockedHandlers(null, briefing.getId(), COMMANDER))
                .extracting(HandlerEntry::id, HandlerEntry::name)
                .containsExactly(org.assertj.core.groups.Tuple.tuple(PLAYER_B_ID, null),
                        org.assertj.core.groups.Tuple.tuple(STRANGER_ID, null));
        assertThat(service.blockableHandlers(null, briefing.getId(), COMMANDER))
                .extracting(HandlerEntry::id, HandlerEntry::name)
                .containsExactly(org.assertj.core.groups.Tuple.tuple(PLAYER_A_ID, "SYN " + PLAYER_A_ID),
                        org.assertj.core.groups.Tuple.tuple(HIDDEN_ID, null));
        assertThat(service.blockableHandlers(null, briefing.getId(), ADMIN)).extracting(HandlerEntry::name)
                .as("an admin sees every profile").containsExactly("SYN " + PLAYER_A_ID, "SYN " + HIDDEN_ID);
    }

    @Test
    void aBlockedHandlerIsNoCandidateAndNoRestrictionsLeaveEverySessionOpen() {
        stored.add(new BriefingHandlerBlock(briefing.getId(), HIDDEN_ID, COMMANDER_ID, EARLIER));

        assertThat(service.blockableHandlers(null, briefing.getId(), ADMIN)).extracting(HandlerEntry::id)
                .containsExactly(PLAYER_A_ID);
        ParticipationRestrictions.Session open = ParticipationRestrictions.NONE.session(null, List.of(PLAYER_A_ID));
        assertThat(open.blocks(PLAYER_A_ID)).isFalse();
        assertThat(open.isRestricted()).isFalse();
    }

    @Test
    void anEmptyTeamHasNoCandidates() {
        briefing = briefing.toBuilder().clearTeam().build();
        when(persistence.findById(briefing.getId())).thenReturn(Optional.of(briefing));

        assertThat(service.blockableHandlers(null, briefing.getId(), COMMANDER)).isEmpty();
    }

    @Test
    void theCommanderUnblocksAHandler() {
        stored.add(new BriefingHandlerBlock(briefing.getId(), PLAYER_A_ID, COMMANDER_ID, EARLIER));

        assertThat(service.unblock(ALPHA, briefing.getId(), PLAYER_A_ID, COMMANDER)).isEmpty();
        assertThat(events.history).singleElement().satisfies(event -> assertThat(event.history().entries())
                .extracting(EventHistoryEntry::textKey).containsExactly(HistoryAction.HANDLER_UNBLOCKED.key()));

        events.history.clear();
        service.unblock(ALPHA, briefing.getId(), PLAYER_A_ID, COMMANDER);
        assertThat(events.history).as("a handler who is not blocked changes nothing").isEmpty();
    }

    @Test
    void onlyTheCommanderAJudgeOrAnAdminManagesTheBlocks() {
        assertThatThrownBy(() -> service.blockedHandlers(null, briefing.getId(), ORGA))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.block(null, briefing.getId(), PLAYER_A_ID, PLAYER_A))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.unblock(null, briefing.getId(), PLAYER_A_ID, ORGA))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verify(blocks, never()).save(any());
        verify(blocks, never()).delete(any(), any());
    }

    @Test
    void aBriefingTheCallerMayNotSeeLooksLikeAMissingOne() {
        UUID unknown = UUID.randomUUID();
        when(briefings.findByIdForRequest(eq(unknown), any(), anyBoolean(), any())).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.blockableHandlers(ALPHA, unknown, COMMANDER))
                .isInstanceOf(BriefingNotFoundException.class);

        UUID vanished = UUID.randomUUID();
        when(briefings.findByIdForRequest(eq(vanished), any(), anyBoolean(), any())).thenReturn(Optional.of(briefing));
        when(persistence.findById(vanished)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.blockedHandlers(ALPHA, vanished, COMMANDER))
                .isInstanceOf(BriefingNotFoundException.class);
    }

    private void assertBlockRefused(final UUID handler, final OperativeCaller caller, final String code) {
        assertThatThrownBy(() -> service.block(ALPHA, briefing.getId(), handler, caller))
                .isInstanceOfSatisfying(InvalidBriefingException.class, exception -> assertThat(
                        exception.violationCodes()).extracting(Violation::field, Violation::code)
                        .containsExactly(org.assertj.core.groups.Tuple.tuple("handler", code)));
        verify(blocks, never()).save(any());
    }

    private void profile(final UUID id, final boolean publiclyVisible) {
        profileStore.put(id, UserProfile.builder().id(id).name("SYN " + id).publiclyVisible(publiclyVisible)
                .roles(Set.of(UserRole.HANDLER)).blacklist(Set.of()).created(EARLIER).modified(EARLIER).build());
    }

    private Operative known(final Operative operative) {
        operativeStore.put(operative.getId(), operative);
        return operative;
    }
}
