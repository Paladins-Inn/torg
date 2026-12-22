/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.dcis.api.keycloak.KeycloakAdminProperties;
import de.paladinsinn.torg.dcis.api.keycloak.KeycloakAdminRoleAdapter;
import de.paladinsinn.torg.dcis.api.keycloak.UnconfiguredRoleAdapter;
import org.junit.jupiter.api.Test;

import java.time.Clock;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The roles at Keycloak are changed only with a configured admin client (ADR-056).
 */
class UserProfileConfigurationTest {
    private final UserProfileConfiguration configuration = new UserProfileConfiguration();

    @Test
    void withoutAdminClientNoRoleChanges() {
        assertThat(configuration.identityProviderRolePort(new KeycloakAdminProperties(), "", Clock.systemUTC()))
                .isInstanceOf(UnconfiguredRoleAdapter.class);
    }

    @Test
    void aConfiguredAdminClientChangesRolesAtKeycloak() {
        KeycloakAdminProperties properties = new KeycloakAdminProperties();
        properties.setIssuer("https://sso.example.invalid/realms/syn");
        properties.setClientId("dcis-admin");
        properties.setClientSecret("syn-secret");

        assertThat(configuration.identityProviderRolePort(properties, "dcis", Clock.systemUTC()))
                .isInstanceOf(KeycloakAdminRoleAdapter.class);
    }
}
