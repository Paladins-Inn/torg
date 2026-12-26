/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain.event;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/** The domain events of the user profiles (ADR-064): the change of the roles and the closing. */
class UserProfileEventsTest {
    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");
    private static final UUID PROFILE = UUID.fromString("0c000000-0000-4000-8000-000000000001");

    @Test
    void aChangeNamesTheGrantedAndTheRevokedRoles() {
        UserProfileRolesChanged changed = new UserProfileRolesChanged(PROFILE, Set.of("judge", "handler"),
                Set.of("handler", "commander"), RoleChangeCause.RESIGNED, PROFILE, NOW);
        assertThat(changed.granted()).containsExactly("commander");
        assertThat(changed.revoked()).containsExactly("judge");
        assertThat(changed.lost("judge")).isTrue();
        assertThat(changed.lost("handler")).isFalse();
        assertThat(changed.lost("commander")).isFalse();
        assertThat(changed.profileId()).isEqualTo(PROFILE);
        assertThat(changed.actorProfileId()).isEqualTo(PROFILE);
        assertThat(changed.occurredAt()).isEqualTo(NOW);
        UserProfileEvent event = changed;
        assertThat(event.profileId()).isEqualTo(PROFILE);
        assertThat(changed.cause()).isEqualTo(RoleChangeCause.RESIGNED);
    }

    @Test
    void missingRolesAreEmptyAndTheRequiredPartsAreChecked() {
        UserProfileRolesChanged changed = new UserProfileRolesChanged(PROFILE, null, null, RoleChangeCause.SYNCHRONIZED,
                null, NOW);
        assertThat(changed.before()).isEmpty();
        assertThat(changed.after()).isEmpty();
        assertThatNullPointerException().isThrownBy(() -> new UserProfileRolesChanged(null, Set.of(), Set.of(),
                RoleChangeCause.CHANGED, null, NOW));
        assertThatNullPointerException().isThrownBy(() -> new UserProfileRolesChanged(PROFILE, Set.of(), Set.of(),
                null, null, NOW));
        assertThatNullPointerException().isThrownBy(() -> new UserProfileRolesChanged(PROFILE, Set.of(), Set.of(),
                RoleChangeCause.CHANGED, null, null));
    }

    @Test
    void theClosingKeepsTheRolesOfTheProfile() {
        UserProfileClosed closed = new UserProfileClosed(PROFILE, Set.of("judge"), null, NOW);
        assertThat(closed.roles()).containsExactly("judge");
        assertThat(closed.actorProfileId()).isNull();
        assertThat(new UserProfileClosed(PROFILE, null, PROFILE, NOW).roles()).isEmpty();
        assertThatNullPointerException().isThrownBy(() -> new UserProfileClosed(null, Set.of(), null, NOW));
        assertThatNullPointerException().isThrownBy(() -> new UserProfileClosed(PROFILE, Set.of(), null, null));
    }
}
