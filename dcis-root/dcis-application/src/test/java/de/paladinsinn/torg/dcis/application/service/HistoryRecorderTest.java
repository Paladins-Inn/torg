/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.LegalEntryNotWrittenException;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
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
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.CLOCK;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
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

    /** What the adapter does after the commit of the use case. */
    private List<HistoryEntry> record(final HistoryEvent event) {
        PendingHistory pending = recorder.record(event);
        return pending.store(pending.occurredAt());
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

        List<HistoryEntry> result = record(event(ACTOR, null,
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
        List<HistoryEntry> result = record(event(ACTOR, "  SYN text  ",
                entry(HistoryOwnerType.MISSION, MISSION_ID, true),
                entry(HistoryOwnerType.BRIEFING, UUID.randomUUID(), false)));

        assertThat(result).extracting(HistoryEntry::getData)
                .containsExactly("SYN text", "history.default.modified[]");
    }

    @Test
    void aBlankOrMissingTextKeepsTheDefaultText() {
        for (String text : new String[] {null, "", "   "}) {
            List<HistoryEntry> result = record(event(ACTOR, text,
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

        List<HistoryEntry> result = record(assigned(operative, FORMER, " SYN text "));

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
    }

    @Test
    void anAssignmentWithoutFormerOwnerWritesNoEntryForOne() {
        UUID operative = UUID.randomUUID();

        List<HistoryEntry> result = record(assigned(operative, null, null));

        assertThat(result).extracting(HistoryEntry::getOwnerId).containsExactly(operative, operative, PROFILE_ID);
        assertThat(result.get(0).getData()).isEqualTo("history.default.owner_assigned[history.owner.operative[]]");
        assertThat(result.get(1).getData()).isEqualTo("history.operative.owner_changed[none, " + PROFILE_ID + "]");
    }

    @Test
    void theActorIsTheCreatorOfEveryEntryAndNobodyWritesForTheOrganisation() {
        List<HistoryEntry> byActor = record(event(ACTOR, null,
                entry(HistoryOwnerType.MISSION, MISSION_ID, true),
                entry(HistoryOwnerType.BRIEFING, UUID.randomUUID(), false)));
        List<HistoryEntry> byOrganisation = record(event(null, null,
                entry(HistoryOwnerType.MISSION, MISSION_ID, true)));

        assertThat(byActor).extracting(HistoryEntry::getCreator).containsExactly(ACTOR, ACTOR);
        assertThat(byOrganisation).extracting(HistoryEntry::getCreator).containsExactly((UUID) null);
    }

    @Test
    void theEntriesOfUserProfilesGoToTheSharedProfileAndAllOthersToTheHistoryOfTheDcis() {
        UUID operative = UUID.randomUUID();

        List<HistoryEntry> result = record(event(ACTOR, null,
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

        List<HistoryEntry> result = record(event(ACTOR, null,
                entry(HistoryOwnerType.USER_PROFILE, PROFILE_ID, false)));

        assertThat(result).containsExactly(fromProfiles);
    }

    @Test
    void anEventWithoutEntriesWritesNothing() {
        assertThat(record(event(ACTOR, "SYN text"))).isEmpty();

        verify(persistence, never()).append(any());
        verify(profiles, never()).append(any());
    }

    @Test
    void nothingIsWrittenBeforeTheCommitAndTheEntriesKeepTheTimeOfTheEvent() {
        PendingHistory pending = recorder.record(event(ACTOR, null, entry(HistoryOwnerType.MISSION, MISSION_ID, true),
                entry(HistoryOwnerType.MISSION, MISSION_ID, false)));

        verify(persistence, never()).append(any());
        assertThat(pending.occurredAt()).isEqualTo(ServiceFixtures.NOW.toInstant());
        assertThat(pending.actor()).isEqualTo(ACTOR);
        assertThat(pending.requested()).hasSize(2);

        List<HistoryEntry> stored = pending.store(pending.occurredAt());
        assertThat(stored).extracting(HistoryEntry::getCreated).as("a microsecond keeps the order")
                .containsExactly(ServiceFixtures.NOW, ServiceFixtures.NOW.plusNanos(1000));
        assertThat(stored).noneMatch(HistoryEntry::isLegal);
        assertThat(pending.store(pending.occurredAt())).as("a repetition stores the same entries")
                .extracting(HistoryEntry::getId).containsExactlyElementsOf(stored.stream().map(HistoryEntry::getId)
                        .toList());
    }

    @Test
    void aTextThatTheDatabaseRefusesIsReplacedByTheDefaultTextOnce() {
        PendingHistory pending = recorder.record(event(ACTOR, "SYN text", entry(HistoryOwnerType.MISSION, MISSION_ID, true),
                entry(HistoryOwnerType.BRIEFING, MISSION_ID, false)));
        HistoryEntry refused = pending.store(pending.occurredAt()).getFirst();

        assertThat(pending.dropUserText()).singleElement().satisfies(
                changed -> assertThat(changed.ownerType()).isEqualTo(HistoryOwnerType.MISSION));
        assertThat(pending.dropUserText()).as("nothing is left to replace").isEmpty();

        HistoryEntry stored = pending.store(pending.occurredAt()).getFirst();
        assertThat(stored.getId()).isEqualTo(refused.getId());
        assertThat(stored.getData()).isEqualTo("history.default.modified[]");
        assertThat(stored.getCreator()).isEqualTo(ACTOR);
        assertThat(recorder.record(event(ACTOR, null, entry(HistoryOwnerType.MISSION, MISSION_ID, true))).dropUserText())
                .as("no text of a user").isEmpty();
    }

    @Test
    void anEntryOfAnOperativeThatWasDeletedMeanwhileKeepsNoTextOfTheUser() {
        UUID operative = UUID.randomUUID();
        OperativeEvent saved = new OperativeEvent(DcisChange.UPDATED, Operative.builder().id(operative).version(4)
                .name("Syn Runner").build(), EventHistory.of(ACTOR, "Renamed from Old Name",
                entry(HistoryOwnerType.OPERATIVE, operative, true)));
        assertThat(record(saved)).extracting(HistoryEntry::getData).containsExactly("Renamed from Old Name");

        when(persistence.lockErasedOperative(operative, 4)).thenReturn(true);

        assertThat(record(saved)).singleElement().satisfies(stored -> {
            assertThat(stored.getData()).isEqualTo("history.default.modified[]");
            assertThat(stored.getCreator()).as("the creator exists").isEqualTo(ACTOR);
        });
    }

    @Test
    void anEntryOfAPurgedUserProfileNamesNobodyAndAPurgedProfileGetsNoEntry() {
        when(persistence.lockProfiles(any())).thenReturn(Set.of(ACTOR));

        List<HistoryEntry> result = record(event(ACTOR, "SYN text", entry(HistoryOwnerType.MISSION, MISSION_ID, true),
                entry(HistoryOwnerType.USER_PROFILE, ACTOR, false), entry(HistoryOwnerType.USER_PROFILE, PROFILE_ID, false)));

        assertThat(result).extracting(HistoryEntry::getOwnerId).containsExactly(MISSION_ID, PROFILE_ID);
        assertThat(result).extracting(HistoryEntry::getCreator).containsOnlyNulls();
        assertThat(result.getFirst().getData()).isEqualTo("history.default.modified[]");
        verify(persistence).lockProfiles(Set.of(ACTOR, PROFILE_ID));
    }

    @Test
    void anEntryWithoutProfilesLocksNone() {
        record(event(null, null, entry(HistoryOwnerType.MISSION, MISSION_ID, true)));

        verify(persistence, never()).lockProfiles(any());
        verify(persistence, never()).lockErasedOperative(any(), any());
    }

    @Test
    void theLegalEntriesAreWrittenAtOnceAndTheOthersLater() {
        EventHistoryEntry legal = entry(HistoryOwnerType.OPERATIVE, MISSION_ID, false).asLegal();

        PendingHistory pending = recorder.record(event(ACTOR, "SYN text of the user",
                entry(HistoryOwnerType.MISSION, MISSION_ID, true), legal));

        ArgumentCaptor<HistoryEntry> written = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence).append(written.capture());
        assertThat(written.getValue().isLegal()).isTrue();
        assertThat(written.getValue().getOwnerType()).isEqualTo(HistoryOwnerType.OPERATIVE);
        assertThat(written.getValue().getData()).as("never the text of the user").isEqualTo("history.default.modified[]");
        assertThat(written.getValue().getCreated()).isEqualTo(ServiceFixtures.NOW);
        assertThat(pending.requested()).singleElement().satisfies(
                ordinary -> assertThat(ordinary.ownerType()).isEqualTo(HistoryOwnerType.MISSION));
        assertThat(pending.occurredAt()).isEqualTo(ServiceFixtures.NOW.plusNanos(1000).toInstant());
    }

    @Test
    void aLegalEntryThatCannotBeWrittenStopsTheAction() {
        IllegalStateException failure = new IllegalStateException("db");
        when(persistence.append(any())).thenThrow(failure);

        assertThatThrownBy(() -> recorder.record(event(ACTOR, null,
                entry(HistoryOwnerType.OPERATIVE, MISSION_ID, false).asLegal())))
                .isInstanceOfSatisfying(LegalEntryNotWrittenException.class, refused -> {
                    assertThat(refused.getOwnerType()).isEqualTo(HistoryOwnerType.OPERATIVE);
                    assertThat(refused.getOwnerId()).isEqualTo(MISSION_ID);
                    assertThat(refused).hasCause(failure).hasMessageContaining(MISSION_ID.toString());
                });
    }

    @Test
    void theEntriesAreWrittenInTheOrderOfTheEvent() {
        List<UUID> ids = new ArrayList<>();
        EventHistoryEntry[] entries = new EventHistoryEntry[5];
        for (int i = 0; i < entries.length; i++) {
            ids.add(UUID.randomUUID());
            entries[i] = entry(HistoryOwnerType.FACTION, ids.get(i), false);
        }

        List<HistoryEntry> result = record(event(ACTOR, null, entries));

        assertThat(result).extracting(HistoryEntry::getOwnerId).containsExactlyElementsOf(ids);
    }

    @Test
    void theEntryOfTheChangedProfileOfAProfileEventIsAChangeAndOtherProfileEntriesAreNotes() {
        when(profiles.appendChange(any())).thenAnswer(call -> call.getArgument(0));
        UUID other = UUID.randomUUID();

        List<HistoryEntry> result = record(new UserProfileDataEvent(DcisChange.UPDATED,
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
        List<HistoryEntry> result = record(event(ACTOR, null,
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
