/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UserProfileTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-21T10:15:30Z"), ZoneOffset.UTC);
    private static final Clock LATER = Clock.fixed(Instant.parse("2026-12-22T08:00:00Z"), ZoneOffset.UTC);
    private static final OffsetDateTime NOW = OffsetDateTime.now(CLOCK);
    private static final String ISSUER = "https://sso.example.invalid/realms/syn";

    private static UserProfile profile() {
        return UserProfile.newFor(ISSUER, "syn-subject", "syn-user", "SYN User", " syn@example.invalid ",
                Set.of(UserRole.COMMANDER), CLOCK);
    }

    @Test
    void aNewProfileHasTheIdentityExactlyTheGivenRolesAndIsPrivate() {
        UserProfile profile = profile();

        assertThat(profile.getId()).isNotNull();
        assertThat(profile.getVersion()).isNull();
        assertThat(profile.getIssuer()).isEqualTo(ISSUER);
        assertThat(profile.getSubject()).isEqualTo("syn-subject");
        assertThat(profile.getUserName()).isEqualTo("syn-user");
        assertThat(profile.getName()).isEqualTo("SYN User");
        assertThat(profile.getEmail()).isEqualTo("syn@example.invalid");
        assertThat(profile.isLocked()).isFalse();
        assertThat(profile.isActive()).isTrue();
        assertThat(profile.isPubliclyVisible()).isFalse();
        assertThat(profile.getRoles()).containsExactly(UserRole.COMMANDER);
        assertThat(profile.getBlacklist()).isEmpty();
        assertThat(profile.getCreated()).isEqualTo(NOW);
        assertThat(profile.getModified()).isEqualTo(NOW);
        assertThat(profile.isDeleted()).isFalse();
        assertThat(profile.hasRole(UserRole.COMMANDER)).isTrue();
        assertThat(profile.hasRole(UserRole.ADMIN)).isFalse();
    }

    @Test
    void aMissingNameBecomesTheUserNameAndABlankEmailIsDropped() {
        UserProfile unnamed = UserProfile.newFor(ISSUER, "s", "syn-user", null, null, null, CLOCK);
        UserProfile blank = UserProfile.newFor(ISSUER, "s", "syn-user", "  ", "  ", Set.of(), CLOCK);

        assertThat(unnamed.getName()).isEqualTo("syn-user");
        assertThat(unnamed.getEmail()).isNull();
        assertThat(unnamed.getRoles()).isEmpty();
        assertThat(blank.getName()).isEqualTo("syn-user");
        assertThat(blank.getEmail()).isNull();
    }

    @Test
    void emptyRolesAndAnEmptyBlacklistHoldEvenForABuiltProfile() {
        UserProfile built = UserProfile.builder().id(UUID.randomUUID()).build();

        assertThat(built.getRoles()).isEmpty();
        assertThat(built.getBlacklist()).isEmpty();
        assertThatThrownBy(() -> built.getRoles().add(UserRole.ADMIN))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void detailsChangeNameVisibilityAndBlacklistOnly() {
        UserProfile profile = profile();
        UUID blocked = UUID.randomUUID();

        UserProfile changed = profile.withDetails(" SYN Renamed ", true, Set.of(blocked), LATER);

        assertThat(changed.getId()).isEqualTo(profile.getId());
        assertThat(changed.getName()).isEqualTo("SYN Renamed");
        assertThat(changed.isPubliclyVisible()).isTrue();
        assertThat(changed.getBlacklist()).containsExactly(blocked);
        assertThat(changed.getRoles()).isEqualTo(profile.getRoles());
        assertThat(changed.getEmail()).isEqualTo(profile.getEmail());
        assertThat(changed.getCreated()).isEqualTo(NOW);
        assertThat(changed.getModified()).isEqualTo(OffsetDateTime.now(LATER));
        assertThat(profile.getName()).as("the original stays unchanged").isEqualTo("SYN User");

        UserProfile cleared = changed.withDetails(null, false, null, LATER);
        assertThat(cleared.getName()).isNull();
        assertThat(cleared.getBlacklist()).isEmpty();
    }

    @Test
    void rolesChangeToExactlyTheGivenOnesAndHandlerIsNoFixedRole() {
        UserProfile changed = profile().withRoles(Set.of(UserRole.ADMIN), LATER);

        assertThat(changed.getRoles()).containsExactly(UserRole.ADMIN);
        assertThat(changed.getModified()).isEqualTo(OffsetDateTime.now(LATER));
        assertThat(profile().withRoles(null, LATER).getRoles()).isEmpty();
        assertThat(profile().withRoles(new java.util.HashSet<>(java.util.Arrays.asList(UserRole.JUDGE, null)), LATER)
                .getRoles()).containsExactly(UserRole.JUDGE);
    }

    @Test
    void theUserNameFollowsTheLogin() {
        UserProfile renamed = profile().withUserName("syn-renamed", LATER);

        assertThat(renamed.getUserName()).isEqualTo("syn-renamed");
        assertThat(renamed.getModified()).isEqualTo(OffsetDateTime.now(LATER));
    }

    @Test
    void deleteAndRestoreKeepTheData() {
        UserProfile profile = profile().withDetails("SYN User", true, Set.of(UUID.randomUUID()), CLOCK);

        UserProfile deleted = profile.delete(LATER);
        assertThat(deleted.isDeleted()).isTrue();
        assertThat(deleted.getDeleted()).isEqualTo(OffsetDateTime.now(LATER));
        assertThat(deleted.getModified()).isEqualTo(OffsetDateTime.now(LATER));
        assertThat(deleted.getBlacklist()).isEqualTo(profile.getBlacklist());

        UserProfile restored = deleted.restore(CLOCK);
        assertThat(restored.isDeleted()).isFalse();
        assertThat(restored.getModified()).isEqualTo(NOW);
        assertThat(restored.getRoles()).isEqualTo(profile.getRoles());
        assertThat(restored.getBlacklist()).isEqualTo(profile.getBlacklist());
    }

    @Test
    void equalityUsesTheIdOnly() {
        UserProfile profile = profile();

        assertThat(profile.withDetails("Other", true, Set.of(), LATER)).isEqualTo(profile);
        assertThat(profile).isNotEqualTo(profile()).hasSameHashCodeAs(profile.toBuilder().name("x").build());
        assertThat(profile.toString()).contains(profile.getId().toString()).doesNotContain("syn@example.invalid");
    }

    @Test
    void theCommanderFactionsAreEmptyByDefaultSortedAndChangeOnlyThemselves() {
        UserProfile profile = profile();

        assertThat(profile.getCommanderFactions()).isEmpty();
        assertThat(profile.toBuilder().commanderFactions(null).build().getCommanderFactions()).isEmpty();

        UserProfile chosen = profile.withCommanderFactions(Set.of("syn-beta", "syn-alpha"), CLOCK);

        assertThat(chosen.getCommanderFactions()).containsExactly("syn-alpha", "syn-beta");
        assertThat(chosen.getRoles()).isEqualTo(profile.getRoles());
        assertThat(chosen.getModified()).isEqualTo(NOW);
        assertThat(chosen.withCommanderFactions(null, CLOCK).getCommanderFactions()).isEmpty();
    }

    @Test
    void aLockedOrDeactivatedProfileIsNotActive() {
        UserProfile profile = profile();

        UserProfile locked = profile.toBuilder().locked(NOW).build();
        assertThat(locked.isLocked()).isTrue();
        assertThat(locked.isDeleted()).isFalse();
        assertThat(locked.isActive()).isFalse();
        assertThat(profile.delete(CLOCK).isActive()).isFalse();
    }
}
