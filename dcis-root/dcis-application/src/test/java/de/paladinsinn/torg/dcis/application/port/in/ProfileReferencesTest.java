/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.UserRole;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * The value types that reference a user profile (ADR-056).
 */
class ProfileReferencesTest {
    private static final UUID ID = UUID.fromString("00000000-0000-4000-8000-0000000000d1");

    @Test
    void aProfileNameNeedsAnIdButNoName() {
        assertThat(new ProfileName(ID, "SYN Name")).satisfies(name -> {
            assertThat(name.id()).isEqualTo(ID);
            assertThat(name.name()).isEqualTo("SYN Name");
        });
        assertThat(new ProfileName(ID, null).name()).isNull();
        assertThatNullPointerException().isThrownBy(() -> new ProfileName(null, "SYN Name"));
    }

    @Test
    void aSignedInUserHasAProfileAndCopiedRoles() {
        Set<UserRole> roles = new HashSet<>(Set.of(UserRole.HANDLER));
        SignedIn signedIn = new SignedIn(ID, roles);
        roles.add(UserRole.ADMIN);

        assertThat(signedIn.profileId()).isEqualTo(ID);
        assertThat(signedIn.roles()).containsExactly(UserRole.HANDLER);
        assertThat(new SignedIn(ID, null).roles()).isEmpty();
        assertThatNullPointerException().isThrownBy(() -> new SignedIn(null, Set.of()));
    }
}
