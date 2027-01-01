/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */


package de.paladinsinn.security;

import de.paladinsinn.drivethru.token.DrivethruToken;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static de.paladinsinn.security.SecurityTestFixtures.AYSLE;
import static de.paladinsinn.security.SecurityTestFixtures.CORE;
import static de.paladinsinn.security.SecurityTestFixtures.CUSTOMER_ID;
import static de.paladinsinn.security.SecurityTestFixtures.names;
import static de.paladinsinn.security.SecurityTestFixtures.token;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link DriveThruUserDetails}: {@code ROLE_<codex-id>} authority derivation per ownership
 * state, username fallback, and read-only exposure of owned publications.
 */
class DriveThruUserDetailsTest {

    @Test
    void authoritiesDifferBetweenOwnershipStates() {
        DriveThruUserDetails nothingOwned = new DriveThruUserDetails(token(CUSTOMER_ID), List.of());
        DriveThruUserDetails owner = new DriveThruUserDetails(token(CUSTOMER_ID), List.of(CORE, AYSLE));

        assertThat(names(nothingOwned.getAuthorities())).containsExactly("ROLE_DRIVETHRU_USER");
        assertThat(names(owner.getAuthorities()))
                .containsExactly("ROLE_DRIVETHRU_USER", "ROLE_core-rulebook", "ROLE_sourcebook-aysle");
        assertThatThrownBy(() -> owner.getAuthorities().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void usernameUsesCustomerIdWhenPresentAndSubjectOtherwise() {
        DrivethruToken anonymousToken = token(null);
        DriveThruUserDetails withoutCustomer = new DriveThruUserDetails(anonymousToken, List.of());
        DriveThruUserDetails withCustomer = new DriveThruUserDetails(token(CUSTOMER_ID), List.of());

        assertThat(withoutCustomer.getUsername()).isEqualTo(anonymousToken.getSubject());
        assertThat(withoutCustomer.getCustomerId()).isNull();
        assertThat(withCustomer.getUsername()).isEqualTo(CUSTOMER_ID);
        assertThat(withCustomer.getCustomerId()).isEqualTo(CUSTOMER_ID);
    }

    @Test
    void exposesBearerTokenNoPasswordAndAlwaysActiveAccount() {
        DriveThruUserDetails details = new DriveThruUserDetails(token(CUSTOMER_ID), List.of(CORE));

        assertThat(details.getBearerToken()).isEqualTo(SecurityTestFixtures.ACCESS_TOKEN);
        assertThat(details.getPassword()).isNull();
        assertThat(details.isAccountNonExpired()).isTrue();
        assertThat(details.isAccountNonLocked()).isTrue();
        assertThat(details.isCredentialsNonExpired()).isTrue();
        assertThat(details.isEnabled()).isTrue();
    }

    @Test
    void ownedCodexIdsAreReadOnlyView() {
        List<String> backing = new ArrayList<>(List.of(CORE));
        DriveThruUserDetails details = new DriveThruUserDetails(token(CUSTOMER_ID), backing);

        assertThat(details.ownedCodexIds()).containsExactly(CORE);
        assertThatThrownBy(() -> details.ownedCodexIds().add(AYSLE)).isInstanceOf(UnsupportedOperationException.class);
    }
}
