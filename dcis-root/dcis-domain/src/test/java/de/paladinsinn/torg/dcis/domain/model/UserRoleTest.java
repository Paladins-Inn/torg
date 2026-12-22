/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class UserRoleTest {
    @Test
    void theRolesAreExactlyTheUserRolesOfTheRoleConcept() {
        assertThat(UserRole.values()).extracting(UserRole::name)
                .containsExactly("HANDLER", "COMMANDER", "ORGA", "JUDGE", "ADMIN");
        assertThat(UserRole.BASE).isEqualTo(UserRole.HANDLER);
    }

    @Test
    void theGroupIsTheNameInLowerCase() {
        assertThat(Arrays.stream(UserRole.values()).map(UserRole::getGroup))
                .containsExactly("handler", "commander", "orga", "judge", "admin");
    }

    @Test
    void namesAreReadInAnyCase() {
        assertThat(UserRole.of("commander")).contains(UserRole.COMMANDER);
        assertThat(UserRole.of(" ADMIN ")).contains(UserRole.ADMIN);
        assertThat(UserRole.of("player")).isEmpty();
        assertThat(UserRole.of(null)).isEmpty();
    }

    @Test
    void theRoleOfANewProfileIsAddedAndUnknownNamesAreIgnored() {
        assertThat(UserRole.withBase(Arrays.asList("ORGA", "PLAYER", null, "judge")))
                .containsExactlyInAnyOrder(UserRole.HANDLER, UserRole.ORGA, UserRole.JUDGE);
        assertThat(UserRole.withBase(List.of())).containsExactly(UserRole.HANDLER);
        assertThat(UserRole.withBase(null)).containsExactly(UserRole.HANDLER);
    }

    @Test
    void allOfTakesExactlyTheKnownRoles() {
        assertThat(UserRole.allOf(Arrays.asList("ORGA", "PLAYER", null, "judge")))
                .containsExactlyInAnyOrder(UserRole.ORGA, UserRole.JUDGE);
        assertThat(UserRole.allOf(List.of())).isEmpty();
        assertThat(UserRole.allOf(null)).isEmpty();
    }
}
