/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.keycloak;

import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;
import de.paladinsinn.torg.dcis.application.port.in.IdentityProviderUnavailableException;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The check of the account for an API key whose stored roles are no longer recent (ADR-061), against the declarative
 * WireMock mappings in {@code mappings/keycloak-admin} (ADR-012): an enabled account gives its roles, a disabled or
 * missing account gives none, and a failure of Keycloak fails closed. All users are synthetic.
 */
@WireMockTest
class KeycloakAdminActiveRolesTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-24T10:00:00Z"), ZoneOffset.UTC);
    private String base;

    @BeforeEach
    void setUp(final WireMockRuntimeInfo wm) {
        base = wm.getHttpBaseUrl();
    }

    private KeycloakAdminRoleAdapter adapter(final String server) {
        return new KeycloakAdminRoleAdapter(RestClient.create(), server + "/realms/syn-admin", "dcis-admin-test",
                "syn-secret", null, CLOCK);
    }

    @Test
    void anEnabledAccountGivesItsRoles() {
        assertThat(adapter(base).activeRoles("sub-commander")).contains(java.util.Set.of(UserRole.COMMANDER));
    }

    @Test
    void aDisabledAMissingOrAnEmptyAccountGivesNoRoles() {
        assertThat(adapter(base).activeRoles("sub-disabled")).isEmpty();
        assertThat(adapter(base).activeRoles("sub-unknown-account")).as("no stub: Keycloak answers 404").isEmpty();
        assertThat(adapter(base).activeRoles("sub-nobody")).isEmpty();
    }

    @Test
    void aFailureOfKeycloakFailsClosed() {
        assertThatThrownBy(() -> adapter(base).activeRoles("sub-broken"))
                .isInstanceOf(IdentityProviderUnavailableException.class).hasMessageContaining("status=500")
                .hasMessageNotContaining("sub-broken");
        // Nothing listens on port 9 (discard) of the loopback interface: Keycloak is not reachable.
        assertThatThrownBy(() -> adapter("http://127.0.0.1:9").activeRoles("sub-commander"))
                .isInstanceOf(IdentityProviderUnavailableException.class).hasMessageContaining("not reachable");
    }

    @Test
    void withoutAnAdminClientTheCheckFails() {
        UnconfiguredRoleAdapter unconfigured = new UnconfiguredRoleAdapter();

        assertThatThrownBy(() -> unconfigured.activeRoles("sub-commander"))
                .isInstanceOf(IdentityProviderUnavailableException.class);
    }
}
