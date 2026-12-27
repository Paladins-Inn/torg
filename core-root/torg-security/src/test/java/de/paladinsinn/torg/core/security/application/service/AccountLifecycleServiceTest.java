/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.service;

import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.MovingClock;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccessDeniedException;
import de.paladinsinn.torg.core.security.application.port.in.ProfileNotFoundException;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.out.LinkCodePersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.UserProfileEventPublisher;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.domain.event.UserProfileDeleted;
import de.paladinsinn.torg.core.security.domain.event.UserProfileEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.time.Period;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The account lifecycle (data protection concept, ADR-064): close, retention hold, and purge. Replaces the Codex
 * lifecycle of the editorial identities. All data is synthetic.
 */
class AccountLifecycleServiceTest {
    private static final UUID ID = UUID.fromString("00000000-0000-4000-8000-000000000001");

    private final MovingClock clock = new MovingClock();
    private final UserProfilePersistencePort profiles = mock(UserProfilePersistencePort.class);
    private final LinkCodePersistencePort codes = mock(LinkCodePersistencePort.class);
    private final AccountLifecycleService service = new AccountLifecycleService(profiles, codes,
            new ProfileAccess(Fixtures.policy()), Period.ofYears(3), clock, UUID::randomUUID);
    private UserProfile profile;

    @BeforeEach
    void setUp() {
        profile = UserProfile.newFor(ID, new UserProfile.Identity("i", "s"), "u", null, null, Set.of(), null, clock);
        when(profiles.findById(ID)).thenReturn(Optional.of(profile));
        when(profiles.lockAndReadRoles(any(), any())).thenReturn(Fixtures.EVERY_ROLE);
    }

    @Test
    void closingKeepsTheFirstClosingTime() {
        assertThat(service.close(ID)).isTrue();
        ArgumentCaptor<UserProfile> saved = ArgumentCaptor.forClass(UserProfile.class);
        ArgumentCaptor<ProfileHistoryEvent> event = ArgumentCaptor.forClass(ProfileHistoryEvent.class);
        verify(profiles).save(saved.capture(), event.capture());
        assertThat(saved.getValue().getPurgeAfter()).isEqualTo(Instant.parse("2029-12-24T10:00:00Z"));
        assertThat(event.getValue().type()).isEqualTo(ProfileHistoryType.CLOSED);
        assertThat(event.getValue().creatorProfileId()).isNull();

        when(profiles.findById(ID)).thenReturn(Optional.of(saved.getValue()));
        assertThat(service.close(ID)).isTrue();
        verify(profiles, times(1)).save(any(), any());
        assertThat(service.close(UUID.randomUUID())).isFalse();
    }

    @Test
    void theRetentionHoldChangesOnlyWhenItDiffers() {
        assertThat(service.setRetentionHold(ID, false)).isTrue();
        verify(profiles, never()).save(any(), any());
        assertThat(service.setRetentionHold(ID, true)).isTrue();
        when(profiles.findById(ID)).thenReturn(Optional.of(profile.withRetentionHold(true, clock)));
        assertThat(service.setRetentionHold(ID, false)).isTrue();
        ArgumentCaptor<ProfileHistoryEvent> events = ArgumentCaptor.forClass(ProfileHistoryEvent.class);
        verify(profiles, times(2)).save(any(), events.capture());
        assertThat(events.getAllValues()).extracting(ProfileHistoryEvent::type)
                .containsExactly(ProfileHistoryType.RETENTION_HOLD_SET, ProfileHistoryType.RETENTION_HOLD_RELEASED);
        assertThat(service.setRetentionHold(UUID.randomUUID(), true)).isFalse();
    }

    @Test
    void theOwnerClosesTheOwnAccountAndTheAdminOthers() {
        SecurityCaller owner = new SecurityCaller(ID, "i", "s", Set.of());
        SecurityCaller admin = new SecurityCaller(UUID.randomUUID(), "i", "a", Set.of(Fixtures.ADMIN));
        when(profiles.save(any(), any())).thenAnswer(call -> call.getArgument(0));

        UserProfile closed = service.close(ID, owner);
        assertThat(closed.isClosed()).isTrue();
        ArgumentCaptor<ProfileHistoryEvent> event = ArgumentCaptor.forClass(ProfileHistoryEvent.class);
        verify(profiles).save(any(), event.capture());
        assertThat(event.getValue().creatorProfileId()).isEqualTo(ID);
        when(profiles.findById(ID)).thenReturn(Optional.of(closed));
        assertThat(service.close(ID, admin)).isSameAs(closed);

        SecurityCaller ownAdmin = new SecurityCaller(ID, "i", "s", Set.of(Fixtures.ADMIN));
        assertThatThrownBy(() -> service.close(ID, ownAdmin)).isInstanceOf(ProfileAccessDeniedException.class);
        SecurityCaller stranger = new SecurityCaller(UUID.randomUUID(), "i", "x", Set.of());
        assertThatThrownBy(() -> service.close(ID, stranger)).isInstanceOf(ProfileNotFoundException.class);
    }

    @Test
    void onlyTheAdminSetsTheRetentionHold() {
        SecurityCaller admin = new SecurityCaller(UUID.randomUUID(), "i", "a", Set.of(Fixtures.ADMIN));
        when(profiles.save(any(), any())).thenAnswer(call -> call.getArgument(0));
        assertThat(service.setRetentionHold(ID, false, admin)).isSameAs(profile);
        assertThat(service.setRetentionHold(ID, true, admin).isRetentionHold()).isTrue();
        when(profiles.findById(ID)).thenReturn(Optional.of(profile.withRetentionHold(true, clock)));
        assertThat(service.setRetentionHold(ID, false, admin).isRetentionHold()).isFalse();
        assertThatThrownBy(() -> service.setRetentionHold(ID, true, new SecurityCaller(ID, "i", "s", Set.of())))
                .isInstanceOf(ProfileAccessDeniedException.class);
        assertThatThrownBy(() -> service.setRetentionHold(UUID.randomUUID(), true, admin))
                .isInstanceOf(ProfileNotFoundException.class);
    }

    @Test
    void purgingDeletesDueAccountsAndExpiredCodes() {
        when(profiles.purge(MovingClock.START)).thenReturn(List.of(ID, UUID.randomUUID()));
        when(codes.purgeExpired(MovingClock.START)).thenReturn(5);
        assertThat(service.purge()).isEqualTo(2);
        verify(codes).purgeExpired(MovingClock.START);
    }

    @Test
    void theSinglePurgeRunsTheHooksBeforeItDeletesAndPublishes() {
        List<String> calls = new ArrayList<>();
        List<UserProfileEvent> events = new ArrayList<>();
        AccountLifecycleService hooked = new AccountLifecycleService(profiles, codes,
                new ProfileAccess(Fixtures.policy()), Period.ofYears(3), clock, UUID::randomUUID, events::add,
                List.of(id -> calls.add("first " + id), id -> calls.add("second " + id)));
        UUID other = UUID.randomUUID();
        when(profiles.findPurgeDue(MovingClock.START)).thenReturn(List.of(ID, other));
        when(profiles.lockIfPurgeDue(ID, MovingClock.START)).thenReturn(true);
        when(profiles.delete(ID)).thenAnswer(invocation -> calls.add("delete " + ID));

        assertThat(hooked.findPurgeDue()).containsExactly(ID, other);
        assertThat(hooked.purge(ID)).isTrue();
        assertThat(hooked.purge(other)).as("restored, on hold, or not due").isFalse();

        assertThat(calls).containsExactly("first " + ID, "second " + ID, "delete " + ID);
        assertThat(events).containsExactly(
                new UserProfileDeleted(ID, MovingClock.START));
        verify(profiles, never()).delete(other);
    }

    @Test
    void thePurgeOfAllDueAccountsRunsTheHooksOfEachAccount() {
        List<UUID> hooked = new ArrayList<>();
        AccountLifecycleService service = new AccountLifecycleService(profiles, codes,
                new ProfileAccess(Fixtures.policy()), Period.ofYears(3), clock, UUID::randomUUID,
                UserProfileEventPublisher.NONE,
                List.of(hooked::add));
        UUID gone = UUID.randomUUID();
        when(profiles.findPurgeDue(MovingClock.START)).thenReturn(List.of(ID, gone));
        when(profiles.lockIfPurgeDue(ID, MovingClock.START)).thenReturn(true);

        assertThat(service.purge()).isEqualTo(1);

        assertThat(hooked).containsExactly(ID);
        verify(profiles).delete(ID);
        verify(profiles, never()).purge(any());
        verify(codes).purgeExpired(MovingClock.START);
    }

    @Test
    void theExpiredLinkCodesAreDeletedOnTheirOwnWithoutTouchingTheAccounts() {
        when(codes.purgeExpired(MovingClock.START)).thenReturn(3);

        assertThat(service.purgeExpiredLinkCodes()).isEqualTo(3);

        verify(codes).purgeExpired(MovingClock.START);
        verify(profiles, never()).purge(any());
        verify(profiles, never()).findPurgeDue(any());
    }
}
