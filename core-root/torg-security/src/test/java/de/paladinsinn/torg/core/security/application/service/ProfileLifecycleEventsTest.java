/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.service;

import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.MovingClock;
import de.paladinsinn.torg.core.security.application.port.in.LoginIdentity;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileChanges;
import de.paladinsinn.torg.core.security.application.port.out.IdentityProviderRolePort;
import de.paladinsinn.torg.core.security.application.port.out.LinkCodePersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.domain.ProfileExtensions;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.domain.UserProfilePolicy;
import de.paladinsinn.torg.core.security.domain.event.UserProfileCreated;
import de.paladinsinn.torg.core.security.domain.event.UserProfileDeleted;
import de.paladinsinn.torg.core.security.domain.event.UserProfileEvent;
import de.paladinsinn.torg.core.security.domain.event.UserProfileRenamed;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Period;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The events of the lifecycle of a user profile (ADR-064): the first login publishes the creation, a change of the name
 * publishes the new name, and the purge publishes one deletion per deleted profile. The events carry the id and the
 * name only. All data is synthetic.
 */
class ProfileLifecycleEventsTest {
    private static final String ISSUER = "https://idp.invalid";
    private static final UUID OWN_ID = UUID.fromString("0d000000-0000-4000-8000-000000000001");
    private static final UUID NEW_ID = UUID.fromString("0d000000-0000-4000-8000-000000000002");
    private static final SecurityCaller OWNER = new SecurityCaller(OWN_ID, ISSUER, "sub-own", Set.of(Fixtures.HANDLER));

    private final MovingClock clock = new MovingClock();
    private final UserProfilePersistencePort persistence = mock(UserProfilePersistencePort.class);
    private final ProfileHistoryPersistencePort history = mock(ProfileHistoryPersistencePort.class);
    private final IdentityProviderRolePort idp = mock(IdentityProviderRolePort.class);
    private final LinkCodePersistencePort codes = mock(LinkCodePersistencePort.class);
    private final ProfileAccess access = new ProfileAccess(Fixtures.dcisPolicy(true));
    private final List<UserProfileEvent> published = new ArrayList<>();
    private UserProfileService service;

    @BeforeEach
    void setUp() {
        service = new UserProfileService(persistence, history, idp,
                new UserProfilePolicy(new ProfileExtensions(List.of())), access, List.of(), clock, () -> NEW_ID,
                published::add);
        when(persistence.save(any(), any())).thenAnswer(call -> call.getArgument(0));
    }

    private UserProfile own(final String name) {
        UserProfile profile = UserProfile.newFor(OWN_ID, new UserProfile.Identity(ISSUER, "sub-own"), "syn-own",
                name, "syn-own@example.invalid", Set.of(Fixtures.HANDLER), null, clock).toBuilder().version(2L)
                .build();
        when(persistence.findById(OWN_ID)).thenReturn(Optional.of(profile));
        return profile;
    }

    private static UserProfileChanges changes(final String name, final boolean visible) {
        return new UserProfileChanges(2L, name, visible, null, null, null);
    }

    @Test
    void theFirstLoginPublishesTheIdAndTheNameOfTheNewProfile() {
        when(persistence.findByIdentity(any(), any())).thenReturn(Optional.empty());
        when(persistence.findByUserName(any())).thenReturn(Optional.empty());

        service.signInWithBearerToken(new LoginIdentity(ISSUER, "sub-new", "syn-new", "Syn New",
                "syn-new@example.invalid", Set.of(), null));

        assertThat(published).singleElement().isInstanceOfSatisfying(UserProfileCreated.class, created -> {
            assertThat(created.profileId()).isEqualTo(NEW_ID);
            assertThat(created.name()).isEqualTo("Syn New");
            assertThat(created.actorProfileId()).as("the user created the own profile").isEqualTo(NEW_ID);
            assertThat(created.occurredAt()).isNotNull();
        });
    }

    @Test
    void aChangeOfTheNamePublishesTheNewNameAndOtherChangesDoNot() {
        own("Syn Own");

        service.update(OWN_ID, changes("Syn Own", true), OWNER);
        assertThat(published).as("only the visibility changed").noneMatch(UserProfileRenamed.class::isInstance);

        service.update(OWN_ID, changes("Syn Renamed", false), OWNER);
        assertThat(published).filteredOn(UserProfileRenamed.class::isInstance).singleElement()
                .isInstanceOfSatisfying(UserProfileRenamed.class, renamed -> {
            assertThat(renamed.profileId()).isEqualTo(OWN_ID);
            assertThat(renamed.name()).isEqualTo("Syn Renamed");
            assertThat(renamed.actorProfileId()).isEqualTo(OWN_ID);
        });
    }

    @Test
    void thePurgePublishesOneDeletionPerDeletedProfile() {
        UUID other = UUID.fromString("0d000000-0000-4000-8000-000000000003");
        when(persistence.purge(MovingClock.START)).thenReturn(List.of(OWN_ID, other));
        AccountLifecycleService lifecycle = new AccountLifecycleService(persistence, codes, access, Period.ofYears(3),
                clock, UUID::randomUUID, published::add);

        assertThat(lifecycle.purge()).isEqualTo(2);

        assertThat(published).containsExactly(new UserProfileDeleted(OWN_ID, MovingClock.START),
                new UserProfileDeleted(other, MovingClock.START));
    }

    @Test
    void aPurgeWithoutDueProfilesPublishesNothing() {
        when(persistence.purge(MovingClock.START)).thenReturn(List.of());
        AccountLifecycleService lifecycle = new AccountLifecycleService(persistence, codes, access, Period.ofYears(3),
                clock, UUID::randomUUID, published::add);

        assertThat(lifecycle.purge()).isZero();
        assertThat(published).isEmpty();
    }
}
