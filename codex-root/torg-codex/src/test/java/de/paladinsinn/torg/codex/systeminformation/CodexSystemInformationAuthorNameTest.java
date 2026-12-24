/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.systeminformation;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;

import java.time.Instant;
import java.util.HashMap;

import static org.assertj.core.api.Assertions.assertThat;

/** The author of a system information is a display name, not the opaque subject of the login (ADR-059). */
class CodexSystemInformationAuthorNameTest {
    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private static OAuth2AuthenticationToken login(final String preferredUsername, final String name) {
        var claims = new HashMap<String, Object>();
        claims.put("sub", "6f1d2c9e-0000-4000-8000-000000000001");
        if (preferredUsername != null) {
            claims.put("preferred_username", preferredUsername);
        }
        if (name != null) {
            claims.put("name", name);
        }
        var token = new OidcIdToken("token", Instant.now(), Instant.now().plusSeconds(60), claims);
        var user = new DefaultOidcUser(AuthorityUtils.createAuthorityList("ROLE_CHIEF_EDITOR"), token);
        return new OAuth2AuthenticationToken(user, user.getAuthorities(), "keycloak");
    }

    private static String authorOf(final org.springframework.security.core.Authentication authentication) {
        return CodexSystemInformationCallers.displayName(authentication);
    }

    @Test
    void anOidcLoginUsesThePreferredUsername() {
        assertThat(authorOf(login("chief", "Chief Editor"))).isEqualTo("chief");
    }

    @Test
    void withoutAUserNameTheFullNameIsUsed() {
        assertThat(authorOf(login(null, "Chief Editor"))).isEqualTo("Chief Editor");
        assertThat(authorOf(login(" ", "Chief Editor"))).isEqualTo("Chief Editor");
    }

    @Test
    void withoutBothThePrincipalNameIsUsed() {
        assertThat(authorOf(login(null, null))).isEqualTo("6f1d2c9e-0000-4000-8000-000000000001");
    }

    @Test
    void otherLoginsUseThePrincipalName() {
        assertThat(authorOf(new TestingAuthenticationToken("editor", "n/a", "ROLE_EDITOR"))).isEqualTo("editor");
    }

    @Test
    void theCallerCarriesTheDisplayName() {
        var properties = new de.paladinsinn.torg.core.content.systeminformation.TorgSystemInformationProperties();
        properties.setAdminAuthority("ROLE_CHIEF_EDITOR");
        SecurityContextHolder.getContext().setAuthentication(login("chief", null));

        var caller = new CodexSystemInformationCallers(properties).current();

        assertThat(caller.name()).isEqualTo("chief");
        assertThat(caller.admin()).isTrue();
    }
}
