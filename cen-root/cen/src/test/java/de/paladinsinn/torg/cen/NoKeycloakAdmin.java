/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen;

import de.paladinsinn.torg.core.security.application.port.out.IdentityProviderRolePort;
import de.paladinsinn.torg.core.security.keycloak.UnconfiguredRoleAdapter;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/** The roles at the identity provider stay unchanged: the OIDC stand-in is no Keycloak realm (ADR-064). */
@TestConfiguration(proxyBeanMethods = false)
public class NoKeycloakAdmin {
    @Bean
    IdentityProviderRolePort identityProviderRolePort() {
        return new UnconfiguredRoleAdapter();
    }
}
