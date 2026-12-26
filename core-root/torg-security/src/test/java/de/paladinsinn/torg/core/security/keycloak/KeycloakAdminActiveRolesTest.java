/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.keycloak;

import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;
import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.MovingClock;
import de.paladinsinn.torg.core.security.application.port.in.IdentityProviderUnavailableException;
import de.paladinsinn.torg.core.security.domain.RoleGroupMapping;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The check of the account for an API key whose stored roles are no longer recent (ADR-061, ADR-064), against the
 * declarative WireMock mappings in {@code mappings/keycloak-admin} (ADR-012), adapted from the DCIS test of the same
 * name: an enabled account gives its roles, a disabled or missing account gives none, and a failure of Keycloak fails
 * closed. All users are synthetic.
 */
@WireMockTest
class KeycloakAdminActiveRolesTest {
    private KeycloakAdminRoleAdapter adapter;

    @BeforeEach
    void setUp(final WireMockRuntimeInfo wm) {
        adapter = new KeycloakAdminRoleAdapter(RestClient.create(), wm.getHttpBaseUrl() + "/realms/syn-admin",
                "syn-codex-test", "syn-secret", new RoleGroupMapping(Fixtures.catalogue(), "syn-codex"),
                new MovingClock());
    }

    @Test
    void anEnabledAccountGivesItsRoles() {
        assertThat(adapter.activeRoles("sub-chief")).contains(Set.of(Fixtures.CHIEF, Fixtures.EDITOR_A));
    }

    @Test
    void aDisabledAMissingOrAnEmptyAccountGivesNoRoles() {
        assertThat(adapter.activeRoles("sub-disabled")).isEmpty();
        assertThat(adapter.activeRoles("sub-unknown-account")).as("no stub: Keycloak answers 404").isEmpty();
        assertThat(adapter.activeRoles("sub-nobody")).isEmpty();
    }

    @Test
    void aFailureOfKeycloakFailsClosed() {
        assertThatThrownBy(() -> adapter.activeRoles("sub-broken"))
                .isInstanceOf(IdentityProviderUnavailableException.class).hasMessageContaining("status=500")
                .hasMessageNotContaining("sub-broken");
        assertThatThrownBy(() -> adapter.activeRoles("sub-reset"))
                .isInstanceOf(IdentityProviderUnavailableException.class).hasMessageContaining("not reachable");
    }
}
