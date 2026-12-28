/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.service;

import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.security.domain.HistoryVisibility;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import de.paladinsinn.torg.core.security.domain.event.RoleChangeCause;
import de.paladinsinn.torg.core.security.domain.event.UserProfileChanged;
import de.paladinsinn.torg.core.security.domain.event.UserProfileClosed;
import de.paladinsinn.torg.core.security.domain.event.UserProfileCreated;
import de.paladinsinn.torg.core.security.domain.event.UserProfileDeleted;
import de.paladinsinn.torg.core.security.domain.event.UserProfileEvent;
import de.paladinsinn.torg.core.security.domain.event.UserProfileLocked;
import de.paladinsinn.torg.core.security.domain.event.UserProfileRenamed;
import de.paladinsinn.torg.core.security.domain.event.UserProfileRolesChanged;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Every event of a user profile and the history entry that comes from it (ADR-053, ADR-064). */
class ProfileHistoryRecorderTest {
    private static final UUID ENTRY = UUID.fromString("0a000000-0000-4000-8000-000000000001");
    private static final UUID PROFILE = UUID.fromString("0a000000-0000-4000-8000-000000000002");
    private static final UUID ACTOR = UUID.fromString("0a000000-0000-4000-8000-000000000003");
    private static final Instant TIME = Instant.parse("2026-12-28T10:00:00Z");

    private final ProfileHistoryPersistencePort history = mock(ProfileHistoryPersistencePort.class);
    private final ProfileHistoryRecorder recorder = new ProfileHistoryRecorder(history, () -> ENTRY);

    private void assertEntry(final UserProfileEvent event, final UUID creator, final ProfileHistoryType type,
                             final String data) {
        assertThat(recorder.entryOf(event)).contains(new ProfileHistoryEvent(ENTRY, PROFILE, creator, type, data, TIME));
    }

    private static UserProfileRolesChanged roles(final Set<String> before, final Set<String> after,
                                                 final RoleChangeCause cause, final boolean renamed) {
        return new UserProfileRolesChanged(PROFILE, before, after, cause, ACTOR, TIME, renamed);
    }

    @Test
    void theFirstLoginNamesTheRoles() {
        assertEntry(new UserProfileCreated(PROFILE, "Syn", Set.of("judge", "admin"), TIME), PROFILE,
                ProfileHistoryType.CREATED, "roles: admin, judge");
        assertEntry(new UserProfileCreated(PROFILE, "Syn", TIME), PROFILE, ProfileHistoryType.CREATED, "roles: none");
    }

    @ParameterizedTest
    @EnumSource(value = ProfileHistoryType.class, names = {"NOTE", "USER_NAME_CHANGED"}, mode = EnumSource.Mode.EXCLUDE)
    void aChangeHasItsKindAndItsDetails(final ProfileHistoryType type) {
        assertEntry(new UserProfileChanged(PROFILE, type, ACTOR, TIME, "changed: name"), ACTOR, type, "changed: name");
        assertEntry(new UserProfileChanged(PROFILE, type, null, TIME), null, type, null);
    }

    @Test
    void aNewUserNameIsNotNamed() {
        assertEntry(new UserProfileChanged(PROFILE, ProfileHistoryType.USER_NAME_CHANGED, PROFILE, TIME), PROFILE,
                ProfileHistoryType.USER_NAME_CHANGED, "user name changed");
    }

    @Test
    void aChangeOfTheRolesNamesTheDifferences() {
        assertEntry(roles(Set.of("a"), Set.of("c", "b"), RoleChangeCause.CHANGED, false), ACTOR,
                ProfileHistoryType.ROLES_CHANGED, "granted: b, c; revoked: a");
        assertEntry(roles(Set.of("a"), Set.of(), RoleChangeCause.RELOADED, false), ACTOR,
                ProfileHistoryType.ROLES_RELOADED, "granted: none; revoked: a");
        assertEntry(roles(Set.of(), Set.of("a"), RoleChangeCause.SYNCHRONIZED, true), ACTOR,
                ProfileHistoryType.ROLES_SYNCHRONIZED, "granted: a; revoked: none; user name changed");
    }

    @Test
    void aResignationNamesTheRoleAndTheOtherDifferencesOfTheIdentityProvider() {
        assertEntry(roles(Set.of("a", "b"), Set.of("b"), RoleChangeCause.RESIGNED, false), ACTOR,
                ProfileHistoryType.ROLE_RESIGNED, "resigned: a");
        assertEntry(roles(Set.of("a", "b"), Set.of(), RoleChangeCause.RESIGNED, false), ACTOR,
                ProfileHistoryType.ROLE_RESIGNED, "resigned; granted: none; revoked: a, b");
        assertEntry(roles(Set.of("a"), Set.of("c"), RoleChangeCause.RESIGNED, false), ACTOR,
                ProfileHistoryType.ROLE_RESIGNED, "resigned; granted: c; revoked: a");
    }

    @Test
    void theOwnerIsTheCreatorAtTheCheckOfAnApiKey() {
        assertEntry(new UserProfileRolesChanged(PROFILE, Set.of("a"), Set.of(), RoleChangeCause.API_KEY_CHECK, null,
                TIME), PROFILE, ProfileHistoryType.ROLES_SYNCHRONIZED, "API key check; granted: none; revoked: a");
    }

    @Test
    void theClosingNamesTheEndOfTheRetention() {
        assertEntry(new UserProfileClosed(PROFILE, Set.of("a"), ACTOR, TIME, TIME.plusSeconds(60)), ACTOR,
                ProfileHistoryType.CLOSED, "purge after: 2026-12-28T10:01:00Z");
    }

    @Test
    void theOtherEventsHaveNoEntryOfTheirOwn() {
        assertThat(List.of(new UserProfileRenamed(PROFILE, "Syn", ACTOR, TIME), new UserProfileLocked(PROFILE, ACTOR, TIME),
                new UserProfileDeleted(PROFILE, TIME), new UserProfileChanged(PROFILE, ProfileHistoryType.NOTE, ACTOR,
                        TIME))).allSatisfy(event -> assertThat(recorder.entryOf(event)).isEmpty());
    }

    @Test
    void theStoredEntryTakesTheGivenTimeAndKeepsTheRest() {
        recorder.store(new ProfileHistoryEvent(ENTRY, PROFILE, ACTOR, ProfileHistoryType.LOCKED, "d", TIME,
                HistoryVisibility.SECRET), TIME.plusSeconds(1));
        verify(history).append(new ProfileHistoryEvent(ENTRY, PROFILE, ACTOR, ProfileHistoryType.LOCKED, "d",
                TIME.plusSeconds(1), HistoryVisibility.SECRET));
    }

    @Test
    void aPurgedProfileGetsNoEntryAndAPurgedCreatorIsNotNamed() {
        ProfileHistoryEvent entry = new ProfileHistoryEvent(ENTRY, PROFILE, ACTOR, ProfileHistoryType.LOCKED, null, TIME);
        when(history.lockProfiles(Set.of(PROFILE, ACTOR))).thenReturn(Set.of(ACTOR), Set.of(PROFILE));

        recorder.store(entry, TIME);
        recorder.store(entry, TIME);

        verify(history).append(new ProfileHistoryEvent(ENTRY, PROFILE, null, ProfileHistoryType.LOCKED, null, TIME));
        verify(history, times(1)).append(any());
    }

    @Test
    void anEntryOfTheSystemHasNoCreatorToCheck() {
        recorder.store(new ProfileHistoryEvent(ENTRY, PROFILE, null, ProfileHistoryType.LOCKED, null, TIME), TIME);

        verify(history).lockProfiles(Set.of(PROFILE));
        verify(history).append(any());
    }

    @Test
    void longDataIsNeverCutInsideACharacter() {
        String start = "x".repeat(ProfileHistoryEvent.MAX_DATA_LENGTH - 1);
        assertThat(new ProfileHistoryEvent(ENTRY, PROFILE, null, ProfileHistoryType.MODIFIED, start + "\ud83d\ude00", TIME)
                .data()).isEqualTo(start);
        assertThat(new ProfileHistoryEvent(ENTRY, PROFILE, null, ProfileHistoryType.MODIFIED, start + "yz", TIME).data())
                .isEqualTo(start + "y");
    }

    @Test
    void theRecorderNeedsItsPorts() {
        assertThatNullPointerException().isThrownBy(() -> new ProfileHistoryRecorder(null, () -> ENTRY));
        assertThatNullPointerException().isThrownBy(() -> new ProfileHistoryRecorder(history, null));
    }
}
