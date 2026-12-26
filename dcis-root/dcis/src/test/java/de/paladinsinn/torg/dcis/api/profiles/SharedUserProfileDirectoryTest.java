/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.profiles;

import de.paladinsinn.torg.core.security.application.port.in.UserProfileFilter;
import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.domain.HistoryVisibility;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.out.UserProfileExtensionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfileSearch;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The anti-corruption layer of the DCIS over the shared user profiles of torg-security (ADR-056, ADR-064): the
 * directory maps the shared profiles to the DCIS read model with the blacklists and the commander factions, maps the
 * searches to the filter of torg-security, and stores the DCIS data with the history event of the change and the
 * optimistic lock of the shared profile. All profiles are synthetic.
 */
class SharedUserProfileDirectoryTest {
    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final String ISSUER = "https://sso.example.invalid/realms/syn";

    private final UserProfilePersistencePort shared = mock(UserProfilePersistencePort.class);
    private final ProfileHistoryPersistencePort history = mock(ProfileHistoryPersistencePort.class);
    private final UserProfileExtensionPersistencePort extensions = mock(UserProfileExtensionPersistencePort.class);
    private SharedUserProfileDirectory directory;

    @BeforeEach
    void setUp() {
        directory = new SharedUserProfileDirectory(shared, history, extensions, CLOCK);
        when(extensions.blacklists(anyCollection())).thenReturn(Map.of());
        when(extensions.commanderFactions(anyCollection())).thenReturn(Map.of());
    }

    private static de.paladinsinn.torg.core.security.domain.UserProfile profile(final String user, final String name,
                                                                               final String... roles) {
        return de.paladinsinn.torg.core.security.domain.UserProfile.builder()
                .id(UUID.nameUUIDFromBytes(user.getBytes(java.nio.charset.StandardCharsets.UTF_8))).version(4L)
                .created(NOW.minusSeconds(60)).modified(NOW.minusSeconds(30)).issuer(ISSUER).subject("sub-" + user)
                .userName(user).name(name).email(user + "@example.invalid").timeZone("Europe/Berlin")
                .publiclyVisible(true).roles(Set.of(roles)).attributes(Map.of()).build();
    }

    private static de.paladinsinn.torg.core.security.application.port.in.Page<
            de.paladinsinn.torg.core.security.domain.UserProfile> page(
            final List<de.paladinsinn.torg.core.security.domain.UserProfile> content, final int number,
            final int size, final long total) {
        return new de.paladinsinn.torg.core.security.application.port.in.Page<>(content, number, size, total);
    }

    @Test
    void theDirectoryNeedsItsCollaborators() {
        assertThatNullPointerException().isThrownBy(() -> new SharedUserProfileDirectory(null, history, extensions,
                CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new SharedUserProfileDirectory(shared, null, extensions,
                CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new SharedUserProfileDirectory(shared, history, null,
                CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new SharedUserProfileDirectory(shared, history, extensions,
                null));
    }

    @Test
    void aSharedProfileBecomesTheReadModelWithTheDataOfTheDcis() {
        var stored = profile("syn-owner", "SYN Owner", "handler", "judge", "player").toBuilder()
                .closedAt(NOW).locked(NOW.minusSeconds(5)).build();
        UUID blocked = UUID.randomUUID();
        when(shared.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(extensions.blacklists(List.of(stored.getId()))).thenReturn(Map.of(stored.getId(), Set.of(blocked)));
        when(extensions.commanderFactions(List.of(stored.getId())))
                .thenReturn(Map.of(stored.getId(), Set.of("syn-faction")));

        UserProfile profile = directory.findById(stored.getId()).orElseThrow();

        assertThat(profile.getId()).isEqualTo(stored.getId());
        assertThat(profile.getVersion()).isEqualTo(4);
        assertThat(profile.getIssuer()).isEqualTo(ISSUER);
        assertThat(profile.getSubject()).isEqualTo("sub-syn-owner");
        assertThat(profile.getUserName()).isEqualTo("syn-owner");
        assertThat(profile.getName()).isEqualTo("SYN Owner");
        assertThat(profile.getEmail()).isEqualTo("syn-owner@example.invalid");
        assertThat(profile.getTimeZone()).isEqualTo("Europe/Berlin");
        assertThat(profile.isPubliclyVisible()).isTrue();
        assertThat(profile.getRoles()).as("names that are no DCIS role are dropped")
                .containsExactlyInAnyOrder(UserRole.HANDLER, UserRole.JUDGE);
        assertThat(profile.getCreated()).isEqualTo(OffsetDateTime.ofInstant(NOW.minusSeconds(60), ZoneOffset.UTC));
        assertThat(profile.getModified()).isEqualTo(OffsetDateTime.ofInstant(NOW.minusSeconds(30), ZoneOffset.UTC));
        assertThat(profile.isDeleted()).as("a closed account is deactivated").isTrue();
        assertThat(profile.isLocked()).isTrue();
        assertThat(profile.getBlacklist()).containsExactly(blocked);
        assertThat(profile.getCommanderFactions()).containsExactly("syn-faction");
    }

    @Test
    void aNewProfileWithoutVersionAndLifecycleMapsToNulls() {
        var fresh = profile("syn-new", "SYN New").toBuilder().version(null).created(null).modified(null).build();

        UserProfile profile = SharedUserProfiles.toDcis(fresh, Set.of(), Set.of());

        assertThat(profile.getVersion()).isNull();
        assertThat(profile.getCreated()).isNull();
        assertThat(profile.isDeleted()).isFalse();
        assertThat(profile.isLocked()).isFalse();
        assertThat(profile.isActive()).isTrue();
    }

    @Test
    void theIdentityAndTheUserNameFindTheProfile() {
        var stored = profile("syn-owner", "SYN Owner");
        when(shared.findByIdentity(ISSUER, "sub-syn-owner")).thenReturn(Optional.of(stored));
        when(shared.findByUserName("syn-owner")).thenReturn(Optional.of(stored));

        assertThat(directory.findByIdentity(ISSUER, "sub-syn-owner")).map(UserProfile::getId)
                .contains(stored.getId());
        assertThat(directory.findByUserName("syn-owner")).map(UserProfile::getId).contains(stored.getId());
        assertThat(directory.findById(UUID.randomUUID())).isEmpty();
    }

    @Test
    void theProfilesOfIdsAreOrderedByName() {
        var bravo = profile("syn-b", "Bravo");
        var alpha = profile("syn-a", "alpha");
        var unnamed = profile("syn-c", null);
        UUID missing = UUID.randomUUID();
        for (var profile : List.of(alpha, bravo, unnamed)) {
            when(shared.findById(profile.getId())).thenReturn(Optional.of(profile));
        }

        assertThat(directory.findAllById(Arrays.asList(bravo.getId(), missing, alpha.getId(), null, bravo.getId(),
                unnamed.getId()))).extracting(UserProfile::getId)
                .containsExactly(unnamed.getId(), alpha.getId(), bravo.getId());
    }

    @Test
    void aSearchOfEveryoneListsEveryProfileOfTheRole() {
        var judge = profile("syn-judge", "SYN Judge", "judge");
        ArgumentCaptor<UserProfileFilter> filter = ArgumentCaptor.forClass(UserProfileFilter.class);
        when(shared.find(filter.capture(), any())).thenReturn(page(List.of(judge), 1, 5, 6));

        Page<UserProfile> result = directory.find(new UserProfileSearch(UserRole.JUDGE, true, null, null, true),
                new PageRequest(1, 5));

        assertThat(result.content()).extracting(UserProfile::getId).containsExactly(judge.getId());
        assertThat(result.page()).isEqualTo(1);
        assertThat(result.size()).isEqualTo(5);
        assertThat(result.totalElements()).isEqualTo(6);
        assertThat(filter.getValue()).isEqualTo(new UserProfileFilter("judge", null, true, true));
    }

    @Test
    void aSearchOfTheVisibleProfilesListsThePublicOnesAndTheOwnProfile() {
        var own = profile("syn-own", "SYN Own");
        when(shared.findByIdentity(ISSUER, "sub-syn-own")).thenReturn(Optional.of(own));
        ArgumentCaptor<UserProfileFilter> filter = ArgumentCaptor.forClass(UserProfileFilter.class);
        when(shared.find(filter.capture(), any())).thenReturn(page(List.of(), 0, 10, 0));

        directory.find(new UserProfileSearch(null, false, ISSUER, "sub-syn-own", false), new PageRequest(0, 10));
        directory.find(new UserProfileSearch(null, false, ISSUER, "sub-unknown", false), new PageRequest(0, 10));
        directory.find(new UserProfileSearch(null, false, ISSUER, null, false), new PageRequest(0, 10));
        directory.find(new UserProfileSearch(null, false, null, "sub-syn-own", false), new PageRequest(0, 10));

        assertThat(filter.getAllValues()).containsExactly(
                new UserProfileFilter(null, null, false, false, true, own.getId()),
                new UserProfileFilter(null, null, false, false, true, null),
                new UserProfileFilter(null, null, false, false, true, null),
                new UserProfileFilter(null, null, false, false, true, null));
    }

    @Test
    void findAllReadsEveryPageOfTheSearch() {
        int size = de.paladinsinn.torg.core.security.application.port.in.PageRequest.MAX_SIZE;
        List<de.paladinsinn.torg.core.security.domain.UserProfile> first = new ArrayList<>();
        IntStream.range(0, size).forEach(i -> first.add(profile("syn-" + i, "SYN " + i)));
        var last = profile("syn-last", "SYN Last");
        when(shared.find(any(), any())).thenAnswer(call -> {
            de.paladinsinn.torg.core.security.application.port.in.PageRequest request = call.getArgument(1);
            return request.page() == 0 ? page(first, 0, size, size + 1L) : page(List.of(last), 1, size, size + 1L);
        });

        assertThat(directory.findAll(new UserProfileSearch(null, true, null, null, false))).hasSize(size + 1);
    }

    @Test
    void findAllStopsWhenAFullPageIsTheLast() {
        int size = de.paladinsinn.torg.core.security.application.port.in.PageRequest.MAX_SIZE;
        List<de.paladinsinn.torg.core.security.domain.UserProfile> exact = new ArrayList<>();
        IntStream.range(0, size).forEach(i -> exact.add(profile("syn-" + i, "SYN " + i)));
        when(shared.find(any(), any())).thenReturn(page(exact, 0, size, size));

        assertThat(directory.findAll(new UserProfileSearch(null, true, null, null, false))).hasSize(size);
        verify(shared).find(any(), any());
    }

    @Test
    void aChangeStoresTheDataOfTheDcisAndTheHistoryEventWithTheReadVersion() {
        var stored = profile("syn-owner", "SYN Owner", "commander");
        when(shared.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(shared.save(any(), any())).thenAnswer(call -> {
            de.paladinsinn.torg.core.security.domain.UserProfile saved = call.getArgument(0);
            return saved.toBuilder().version(saved.getVersion() + 1).build();
        });
        UUID blocked = UUID.randomUUID();
        UserProfile changed = SharedUserProfiles.toDcis(stored, Set.of(blocked), Set.of("syn-faction"));
        UUID creator = UUID.randomUUID();
        HistoryEntry entry = HistoryEntry.of(HistoryOwnerType.USER_PROFILE, stored.getId(), creator,
                HistoryType.PRIVATE, "Changed the blacklist", CLOCK);

        UserProfile result = directory.save(changed, entry);

        verify(extensions).replaceBlacklist(stored.getId(), Set.of(blocked));
        verify(extensions).replaceCommanderFactions(stored.getId(), Set.of("syn-faction"));
        ArgumentCaptor<de.paladinsinn.torg.core.security.domain.UserProfile> saved =
                ArgumentCaptor.forClass(de.paladinsinn.torg.core.security.domain.UserProfile.class);
        ArgumentCaptor<ProfileHistoryEvent> event = ArgumentCaptor.forClass(ProfileHistoryEvent.class);
        verify(shared).save(saved.capture(), event.capture());
        assertThat(saved.getValue().getVersion()).isEqualTo(4L);
        assertThat(saved.getValue().getModified()).isEqualTo(NOW);
        assertThat(saved.getValue().getRoles()).containsExactly("commander");
        assertThat(event.getValue().id()).isEqualTo(entry.getId());
        assertThat(event.getValue().profileId()).isEqualTo(stored.getId());
        assertThat(event.getValue().creatorProfileId()).isEqualTo(creator);
        assertThat(event.getValue().type()).isEqualTo(ProfileHistoryType.MODIFIED);
        assertThat(event.getValue().visibility()).isEqualTo(HistoryVisibility.PRIVATE);
        assertThat(event.getValue().data()).isEqualTo("Changed the blacklist");
        assertThat(event.getValue().created()).isEqualTo(NOW);
        assertThat(result.getVersion()).isEqualTo(5);
        assertThat(result.getBlacklist()).containsExactly(blocked);
        assertThat(result.getCommanderFactions()).containsExactly("syn-faction");
    }

    @Test
    void aChangeWithoutVersionUsesTheStoredVersion() {
        var stored = profile("syn-owner", "SYN Owner");
        when(shared.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(shared.save(any(), any())).thenAnswer(call -> call.getArgument(0));

        directory.save(SharedUserProfiles.toDcis(stored, Set.of(), Set.of()).toBuilder().version(null).build(),
                HistoryEntry.of(HistoryOwnerType.USER_PROFILE, stored.getId(), null, HistoryType.PUBLIC, "x", CLOCK));

        ArgumentCaptor<de.paladinsinn.torg.core.security.domain.UserProfile> saved =
                ArgumentCaptor.forClass(de.paladinsinn.torg.core.security.domain.UserProfile.class);
        verify(shared).save(saved.capture(), any());
        assertThat(saved.getValue().getVersion()).isEqualTo(4L);
    }

    @Test
    void aConcurrentChangeOfTheSharedProfileIsRefusedLikeOneOfTheDcis() {
        var stored = profile("syn-owner", "SYN Owner");
        when(shared.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(shared.save(any(), any())).thenThrow(new de.paladinsinn.torg.core.security.application.port.in
                .ConcurrentChangeException(stored.getId(), 3L, 4L));
        UserProfile read = SharedUserProfiles.toDcis(stored, Set.of(), Set.of()).toBuilder().version(3).build();
        HistoryEntry entry = HistoryEntry.of(HistoryOwnerType.USER_PROFILE, stored.getId(), null, HistoryType.PUBLIC,
                "x", CLOCK);

        assertThatThrownBy(() -> directory.save(read, entry))
                .isInstanceOfSatisfying(ConcurrentChangeException.class, conflict -> {
                    assertThat(conflict.getType()).isEqualTo(HistoryOwnerType.USER_PROFILE);
                    assertThat(conflict.getId()).isEqualTo(stored.getId());
                });

        var unversioned = stored.toBuilder().version(null).build();
        when(shared.findById(stored.getId())).thenReturn(Optional.of(unversioned));
        assertThatThrownBy(() -> directory.save(read, entry)).isInstanceOf(ConcurrentChangeException.class);
    }

    @Test
    void aChangeOfAMissingProfileStoresNothing() {
        UserProfile missing = SharedUserProfiles.toDcis(profile("syn-gone", "SYN Gone"), Set.of(), Set.of());
        when(shared.findById(missing.getId())).thenReturn(Optional.empty());
        HistoryEntry entry = HistoryEntry.of(HistoryOwnerType.USER_PROFILE, missing.getId(), null, HistoryType.PUBLIC,
                "x", CLOCK);

        assertThatThrownBy(() -> directory.save(missing, entry)).isInstanceOf(NoSuchElementException.class);
        verify(extensions, never()).replaceBlacklist(any(), any());
        verify(shared, never()).save(any(), any());
    }
}
