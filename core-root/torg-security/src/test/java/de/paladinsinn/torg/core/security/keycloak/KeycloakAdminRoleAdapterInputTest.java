/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.keycloak;

import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;
import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.MovingClock;
import de.paladinsinn.torg.core.security.domain.RoleGroupMapping;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

/**
 * The inputs of the adapter (ADR-056, ADR-064): the issuer may end in any number of slashes, and stripping them MUST
 * work as before without time that grows with their number; the roles to set are required. The stubs are those of
 * {@link KeycloakAdminRoleAdapterTest}.
 */
@WireMockTest
class KeycloakAdminRoleAdapterInputTest {
    private KeycloakAdminRoleAdapter adapter(final String issuer) {
        return new KeycloakAdminRoleAdapter(RestClient.create(), issuer, "syn-codex-test", "syn-secret",
                new RoleGroupMapping(Fixtures.catalogue(), "/syn-codex/"), new MovingClock());
    }

    @Test
    void severalTrailingSlashesOfTheIssuerAreIgnored(final WireMockRuntimeInfo wm) {
        assertThat(adapter(wm.getHttpBaseUrl() + "/realms/syn-admin///").roles("sub-chief"))
                .containsExactly(Fixtures.CHIEF, Fixtures.EDITOR_A);
    }

    @Test
    void manyTrailingSlashesOfTheIssuerAreStrippedInLinearTime(final WireMockRuntimeInfo wm) {
        // Many slashes that no end of the text follows: the worst case of the former pattern "/+$".
        String issuer = wm.getHttpBaseUrl() + "/realms/syn-admin" + "/".repeat(100_000) + "x";

        assertTimeoutPreemptively(Duration.ofSeconds(5), () -> assertThat(adapter(issuer)).isNotNull());
    }

    @Test
    void theRolesToSetAreRequired(final WireMockRuntimeInfo wm) {
        KeycloakAdminRoleAdapter adapter = adapter(wm.getHttpBaseUrl() + "/realms/syn-admin");

        assertThatNullPointerException().isThrownBy(() -> adapter.replaceRoles("sub-chief", null))
                .withMessage("roles");
    }
}
