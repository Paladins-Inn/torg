/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPseudonymization;
import de.paladinsinn.torg.dcis.application.port.out.HistoryTextPort;
import de.paladinsinn.torg.dcis.application.port.out.ProfileHistoryPort;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.event.EventHistoryEntry;
import de.paladinsinn.torg.dcis.domain.event.HistoryEvent;
import de.paladinsinn.torg.dcis.domain.event.MissionEvent;
import de.paladinsinn.torg.dcis.domain.event.UserProfileDataEvent;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import org.junit.jupiter.api.BeforeEach;
import de.paladinsinn.torg.dcis.domain.event.OperativeEvent;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.CLOCK;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The central writer of the history entries of the domain events (ADR-053): the texts, the creator, the routing of the
 * entries of user profiles, the pseudonymization, and the order of the entries.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class HistoryRecorderTest {
    private static final UUID ACTOR = UUID.fromString("00000000-0000-4000-8000-0000000000b1");
    private static final UUID MISSION_ID = UUID.fromString("00000000-0000-4000-8000-0000000000b2");
    private static final UUID PROFILE_ID = UUID.fromString("00000000-0000-4000-8000-0000000000b3");
    private static final UUID FORMER = UUID.fromString("00000000-0000-4000-8000-0000000000b4");

    /** Shows the key and the arguments, so a test sees what the recorder asked for. */
    private static final HistoryTextPort TEXTS = (key, arguments) -> key + Arrays.toString(arguments);

    @Mock
    private HistoryPersistencePort persistence;
    @Mock
    private ProfileHistoryPort profiles;

    private HistoryRecorder recorder;

    @BeforeEach
    void setUp() {
        recorder = new HistoryRecorder(persistence, profiles, TEXTS, CLOCK);
        when(persistence.append(any())).thenAnswer(call -> call.getArgument(0));
        when(profiles.append(any())).thenAnswer(call -> call.getArgument(0));
    }

    private static HistoryEvent event(final UUID actor, final String text, final EventHistoryEntry... entries) {
        return new MissionEvent(DcisChange.UPDATED, Mission.builder().id(MISSION_ID).build(),
                EventHistory.of(actor, text, entries));
    }

    private static EventHistoryEntry entry(
            final HistoryOwnerType type, final UUID id, final boolean replaceable, final Object... arguments) {
        return EventHistoryEntry.of(type, id, HistoryType.PUBLIC, "history.default.modified", replaceable, arguments);
    }

    @Test
    void theConstructorRejectsMissingCollaborators() {
        assertThatNullPointerException().isThrownBy(() -> new HistoryRecorder(null, profiles, TEXTS, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new HistoryRecorder(persistence, null, TEXTS, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new HistoryRecorder(persistence, profiles, null, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new HistoryRecorder(persistence, profiles, TEXTS, null));
    }

    @Test
    void theDefaultTextNamesTheOwnerTypeByItsDisplayNameAndKeepsOtherArgumentsAsTheyAre() {
        UUID other = UUID.randomUUID();

        List<HistoryEntry> result = recorder.record(event(ACTOR, null,
                entry(HistoryOwnerType.MISSION, MISSION_ID, true, HistoryOwnerType.MISSION, other, 3)));

        assertThat(result).singleElement().satisfies(stored -> {
            assertThat(stored.getData()).isEqualTo(
                    "history.default.modified[history.owner.mission[], " + other + ", 3]");
            assertThat(stored.getOwnerType()).isEqualTo(HistoryOwnerType.MISSION);
            assertThat(stored.getOwnerId()).isEqualTo(MISSION_ID);
            assertThat(stored.getType()).isEqualTo(HistoryType.PUBLIC);
            assertThat(stored.getCreator()).isEqualTo(ACTOR);
            assertThat(stored.getCreated()).isEqualTo(ServiceFixtures.NOW);
        });
        verify(persistence).append(result.getFirst());
    }

    @Test
    void theTextOfTheUserReplacesOnlyReplaceableEntriesAndIsStripped() {
        List<HistoryEntry> result = recorder.record(event(ACTOR, "  SYN text  ",
                entry(HistoryOwnerType.MISSION, MISSION_ID, true),
                entry(HistoryOwnerType.BRIEFING, UUID.randomUUID(), false)));

        assertThat(result).extracting(HistoryEntry::getData)
                .containsExactly("SYN text", "history.default.modified[]");
    }

    @Test
    void aBlankOrMissingTextKeepsTheDefaultText() {
        for (String text : new String[] {null, "", "   "}) {
            List<HistoryEntry> result = recorder.record(event(ACTOR, text,
                    entry(HistoryOwnerType.MISSION, MISSION_ID, true)));

            assertThat(result).extracting(HistoryEntry::getData)
                    .as("text <%s>", text).containsExactly("history.default.modified[]");
        }
    }

    private static OperativeEvent assigned(final UUID operative, final UUID former, final String text) {
        return new OperativeEvent(DcisChange.UPDATED, Operative.builder().id(operative).owner(PROFILE_ID)
                .ownerName("Syn Owner").name("Syn Runner").build(), EventHistory.of(ACTOR, text),
                new OperativeEvent.OwnerChange(former, PROFILE_ID));
    }

    @Test
    void anAssignmentWritesTwoEntriesOfTheOperativeAndOneOfEachUserProfile() {
        UUID operative = UUID.randomUUID();

        List<HistoryEntry> result = recorder.record(assigned(operative, FORMER, " SYN text "));

        assertThat(result).extracting(HistoryEntry::getOwnerType, HistoryEntry::getOwnerId, HistoryEntry::getType,
                HistoryEntry::getCreator, HistoryEntry::getData).containsExactly(
                tuple(HistoryOwnerType.OPERATIVE, operative, HistoryType.PUBLIC, ACTOR, "SYN text"),
                tuple(HistoryOwnerType.OPERATIVE, operative, HistoryType.PRIVATE, null,
                        "history.operative.owner_changed[" + FORMER + ", " + PROFILE_ID + "]"),
                tuple(HistoryOwnerType.USER_PROFILE, FORMER, HistoryType.PRIVATE, ACTOR,
                        "history.profile.operative_handed_over[" + operative + "]"),
                tuple(HistoryOwnerType.USER_PROFILE, PROFILE_ID, HistoryType.PRIVATE, ACTOR,
                        "history.profile.operative_taken_over[" + operative + "]"));
        assertThat(result).allSatisfy(entry -> assertThat(entry.getData()).doesNotContain("Syn Owner", "Syn Runner"));
        verify(persistence).append(result.get(0));
        verify(persistence).append(result.get(1));
        verify(profiles).append(result.get(2));
        verify(profiles).append(result.get(3));
        verify(persistence, never()).pseudonymize(any());
    }

    @Test
    void anAssignmentWithoutFormerOwnerWritesNoEntryForOne() {
        UUID operative = UUID.randomUUID();

        List<HistoryEntry> result = recorder.record(assigned(operative, null, null));

        assertThat(result).extracting(HistoryEntry::getOwnerId).containsExactly(operative, operative, PROFILE_ID);
        assertThat(result.get(0).getData()).isEqualTo("history.default.owner_assigned[history.owner.operative[]]");
        assertThat(result.get(1).getData()).isEqualTo("history.operative.owner_changed[none, " + PROFILE_ID + "]");
    }

    @Test
    void theActorIsTheCreatorOfEveryEntryAndNobodyWritesForTheOrganisation() {
        List<HistoryEntry> byActor = recorder.record(event(ACTOR, null,
                entry(HistoryOwnerType.MISSION, MISSION_ID, true),
                entry(HistoryOwnerType.BRIEFING, UUID.randomUUID(), false)));
        List<HistoryEntry> byOrganisation = recorder.record(event(null, null,
                entry(HistoryOwnerType.MISSION, MISSION_ID, true)));

        assertThat(byActor).extracting(HistoryEntry::getCreator).containsExactly(ACTOR, ACTOR);
        assertThat(byOrganisation).extracting(HistoryEntry::getCreator).containsExactly((UUID) null);
    }

    @Test
    void theEntriesOfUserProfilesGoToTheSharedProfileAndAllOthersToTheHistoryOfTheDcis() {
        UUID operative = UUID.randomUUID();

        List<HistoryEntry> result = recorder.record(event(ACTOR, null,
                entry(HistoryOwnerType.MISSION, MISSION_ID, false),
                entry(HistoryOwnerType.USER_PROFILE, PROFILE_ID, false),
                entry(HistoryOwnerType.OPERATIVE, operative, false)));

        assertThat(result).extracting(HistoryEntry::getOwnerType).containsExactly(HistoryOwnerType.MISSION,
                HistoryOwnerType.USER_PROFILE, HistoryOwnerType.OPERATIVE);
        InOrder order = inOrder(persistence, profiles);
        order.verify(persistence).append(result.get(0));
        order.verify(profiles).append(result.get(1));
        order.verify(persistence).append(result.get(2));
        verify(persistence, never()).append(result.get(1));
        verify(profiles, never()).append(result.get(0));
        verify(profiles, never()).append(result.get(2));
    }

    @Test
    void theStoredEntriesAreWhatThePortsAnswer() {
        HistoryEntry fromProfiles = HistoryEntry.of(HistoryOwnerType.USER_PROFILE, PROFILE_ID, ACTOR,
                HistoryType.PRIVATE, "SYN stored by the profile", CLOCK);
        when(profiles.append(any())).thenReturn(fromProfiles);

        List<HistoryEntry> result = recorder.record(event(ACTOR, null,
                entry(HistoryOwnerType.USER_PROFILE, PROFILE_ID, false)));

        assertThat(result).containsExactly(fromProfiles);
    }

    @Test
    void anEventWithoutEntriesWritesNothing() {
        assertThat(recorder.record(event(ACTOR, "SYN text"))).isEmpty();

        verify(persistence, never()).append(any());
        verify(profiles, never()).append(any());
    }

    @Test
    void thePseudonymizationRewritesTheEntriesOfTheFormerOwnerBeforeTheEntryIsAppended() {
        EventHistoryEntry requested = HistoryEntries.pseudonymization(
                new HistoryOwner(HistoryOwnerType.OPERATIVE, MISSION_ID, FORMER));
        when(persistence.pseudonymize(any())).thenReturn(4);

        List<HistoryEntry> result = recorder.record(event(null, "SYN text of the user", requested));

        assertThat(result).singleElement().satisfies(stored -> {
            // The text of the user never replaces the entry of a pseudonymization.
            assertThat(stored.getData()).isEqualTo("history.default.deleted[history.owner.operative[]]");
            assertThat(stored.getCreator()).isNull();
        });
        InOrder order = inOrder(persistence);
        order.verify(persistence).pseudonymize(new HistoryPseudonymization(HistoryOwnerType.OPERATIVE, MISSION_ID,
                FORMER, HistoryEntry.PSEUDONYMIZED_DATA, ServiceFixtures.NOW));
        order.verify(persistence).append(result.getFirst());
    }

    @Test
    void anEntryWithoutFormerOwnerRewritesNothing() {
        recorder.record(event(ACTOR, null, entry(HistoryOwnerType.MISSION, MISSION_ID, true)));

        verify(persistence, never()).pseudonymize(any());
    }

    @Test
    void theEntriesAreWrittenInTheOrderOfTheEvent() {
        List<UUID> ids = new ArrayList<>();
        EventHistoryEntry[] entries = new EventHistoryEntry[5];
        for (int i = 0; i < entries.length; i++) {
            ids.add(UUID.randomUUID());
            entries[i] = entry(HistoryOwnerType.FACTION, ids.get(i), false);
        }

        List<HistoryEntry> result = recorder.record(event(ACTOR, null, entries));

        assertThat(result).extracting(HistoryEntry::getOwnerId).containsExactlyElementsOf(ids);
    }

    @Test
    void theEntryOfTheChangedProfileOfAProfileEventIsAChangeAndOtherProfileEntriesAreNotes() {
        when(profiles.appendChange(any())).thenAnswer(call -> call.getArgument(0));
        UUID other = UUID.randomUUID();

        List<HistoryEntry> result = recorder.record(new UserProfileDataEvent(DcisChange.UPDATED,
                UserProfile.builder().id(PROFILE_ID).build(), EventHistory.of(ACTOR, null,
                entry(HistoryOwnerType.USER_PROFILE, PROFILE_ID, false),
                entry(HistoryOwnerType.USER_PROFILE, other, false),
                entry(HistoryOwnerType.MISSION, MISSION_ID, false))));

        assertThat(result).hasSize(3);
        verify(profiles).appendChange(result.get(0));
        verify(profiles).append(result.get(1));
        verify(persistence).append(result.get(2));
        verify(profiles, never()).append(result.get(0));
    }

    @Test
    void theEntryOfAProfileInAnotherEventIsANote() {
        List<HistoryEntry> result = recorder.record(event(ACTOR, null,
                entry(HistoryOwnerType.USER_PROFILE, PROFILE_ID, false)));

        verify(profiles).append(result.getFirst());
        verify(profiles, never()).appendChange(any());
    }

    @Test
    void aPortWithoutTheDistinctionStoresAChangeLikeAnyEntry() {
        List<HistoryEntry> stored = new ArrayList<>();
        ProfileHistoryPort port = entry -> {
            stored.add(entry);
            return entry;
        };
        HistoryEntry entry = HistoryEntry.of(HistoryOwnerType.USER_PROFILE, PROFILE_ID, ACTOR, HistoryType.PUBLIC,
                "Synthetic change", CLOCK);

        assertThat(port.appendChange(entry)).isSameAs(entry);
        assertThat(stored).containsExactly(entry);
    }
}
