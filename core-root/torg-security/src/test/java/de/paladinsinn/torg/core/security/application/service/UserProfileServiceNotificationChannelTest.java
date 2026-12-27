/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.service;

import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.MovingClock;
import de.paladinsinn.torg.core.security.application.port.in.InvalidProfileException;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileChanges;
import de.paladinsinn.torg.core.security.application.port.out.IdentityProviderRolePort;
import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.domain.NotificationChannelPreference;
import de.paladinsinn.torg.core.security.domain.ProfileExtensions;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.domain.UserProfilePolicy;
import de.paladinsinn.torg.core.security.domain.Violation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The preferred notification channel of a user profile (ADR-055, ADR-064): the owner and an admin change it, a manager
 * does not, an unknown value is refused, and the history names the field only.
 */
class UserProfileServiceNotificationChannelTest {
    private static final String ISSUER = "https://idp.invalid";
    private static final UUID OWN_ID = UUID.fromString("00000000-0000-4000-8000-000000000011");
    private static final SecurityCaller OWNER = new SecurityCaller(OWN_ID, ISSUER, "sub-own", Set.of());
    private static final SecurityCaller ADMIN = new SecurityCaller(UUID.randomUUID(), ISSUER, "sub-admin",
            Set.of(Fixtures.ADMIN));
    private static final SecurityCaller JUDGE = new SecurityCaller(UUID.randomUUID(), ISSUER, "sub-judge",
            Set.of(Fixtures.JUDGE));

    private final MovingClock clock = new MovingClock();
    private final UserProfilePersistencePort persistence = mock(UserProfilePersistencePort.class);
    private UserProfileService service;
    private UserProfile stored;

    @BeforeEach
    void setUp() {
        service = new UserProfileService(persistence, mock(ProfileHistoryPersistencePort.class),
                mock(IdentityProviderRolePort.class), new UserProfilePolicy(new ProfileExtensions(List.of())),
                new ProfileAccess(Fixtures.dcisPolicy(false)), List.of(), clock, UUID::randomUUID);
        when(persistence.save(any(), any())).thenAnswer(call -> call.getArgument(0));
        stored = UserProfile.newFor(OWN_ID, new UserProfile.Identity(ISSUER, "sub-own"), "syn-own", "Syn Own",
                null, Set.of(Fixtures.HANDLER), null, clock).toBuilder().version(1L).build();
        when(persistence.findById(OWN_ID)).thenAnswer(call -> Optional.of(stored));
        when(persistence.lockAndReadRoles(any(), any())).thenReturn(Fixtures.EVERY_ROLE);
    }

    private UserProfileChanges changes(final String channel) {
        return new UserProfileChanges(null, stored.getName(), stored.isPubliclyVisible(), null, null, channel);
    }

    private ProfileHistoryEvent savedEvent() {
        ArgumentCaptor<ProfileHistoryEvent> event = ArgumentCaptor.forClass(ProfileHistoryEvent.class);
        verify(persistence).save(any(), event.capture());
        return event.getValue();
    }

    @Test
    void theOwnerChoosesAChannelAndTheHistoryNamesTheFieldOnly() {
        UserProfile changed = service.update(OWN_ID, changes("email"), OWNER);

        assertThat(changed.getPreferredNotificationChannel()).isEqualTo(NotificationChannelPreference.EMAIL);
        ProfileHistoryEvent event = savedEvent();
        assertThat(event.type()).isEqualTo(ProfileHistoryType.MODIFIED);
        assertThat(event.data()).isEqualTo("changed: preferredNotificationChannel");
    }

    @Test
    void theAdminChoosesAChannelAndNoneRemovesThePreference() {
        UserProfile changed = service.update(OWN_ID, changes("DISCORD"), ADMIN);
        assertThat(changed.getPreferredNotificationChannel()).isEqualTo(NotificationChannelPreference.DISCORD);

        stored = changed;
        assertThat(service.update(OWN_ID, changes("none"), ADMIN).getPreferredNotificationChannel()).isNull();
    }

    @Test
    void anAbsentValueKeepsTheStoredChannel() {
        stored = stored.withPreferredNotificationChannel(NotificationChannelPreference.EMAIL, clock);

        assertThat(service.update(OWN_ID, changes(null), OWNER)).isSameAs(stored);
        assertThat(service.update(OWN_ID, changes("email"), OWNER)).isSameAs(stored);
        verify(persistence, never()).save(any(), any());
    }

    @Test
    void aManagerDoesNotChangeTheChannel() {
        assertThat(service.update(OWN_ID, changes("email"), JUDGE)).isSameAs(stored);
        verify(persistence, never()).save(any(), any());
    }

    @Test
    void anUnknownChannelIsRefused() {
        assertThatThrownBy(() -> service.update(OWN_ID, changes("pigeon"), OWNER))
                .isInstanceOfSatisfying(InvalidProfileException.class, e -> assertThat(e.getViolations())
                        .containsExactly(Violation.of("preferredNotificationChannel", Violation.NOT_ALLOWED,
                                "discord, email, none")));
        verify(persistence, never()).save(any(), any());
    }

    @Test
    void theChangesWithoutAChannelKeepTheStoredOne() {
        assertThat(new UserProfileChanges(1L, "n", false, null, null).preferredNotificationChannel()).isNull();
        assertThat(new UserProfileChanges(1L, "n", false, null, null, "email").preferredNotificationChannel())
                .isEqualTo("email");
    }
}
