/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.systeminformation;

import de.paladinsinn.torg.core.content.systeminformation.TorgSystemInformationProperties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;

/** The caller of the admin pages of the system information (ADR-059): admin only with the configured authority. */
class CodexSystemInformationCallersTest {
    private final TorgSystemInformationProperties properties = new TorgSystemInformationProperties();
    private final CodexSystemInformationCallers callers;

    CodexSystemInformationCallersTest() {
        properties.setAdminAuthority("ROLE_CHIEF_EDITOR");
        callers = new CodexSystemInformationCallers(properties);
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void aUserWithTheAdminAuthorityIsAnAdmin() {
        SecurityContextHolder.getContext().setAuthentication(
                new TestingAuthenticationToken("chief", "n/a", "ROLE_EDITOR_x", "ROLE_CHIEF_EDITOR"));

        var caller = callers.current();

        assertThat(caller.name()).isEqualTo("chief");
        assertThat(caller.admin()).isTrue();
    }

    @Test
    void aUserWithOtherAuthoritiesIsNoAdmin() {
        SecurityContextHolder.getContext().setAuthentication(
                new TestingAuthenticationToken("editor", "n/a", "ROLE_EDITOR_x"));

        assertThat(callers.current().admin()).isFalse();
    }

    @Test
    void aVisitorWithoutALoginIsNoAdmin() {
        assertThat(callers.current().admin()).isFalse();
        assertThat(callers.current().name()).isEqualTo("anonymous");

        SecurityContextHolder.getContext().setAuthentication(new AnonymousAuthenticationToken("key", "anon",
                AuthorityUtils.createAuthorityList("ROLE_CHIEF_EDITOR")));
        assertThat(callers.current().admin()).isFalse();

        var unauthenticated = new TestingAuthenticationToken("x", "n/a", "ROLE_CHIEF_EDITOR");
        unauthenticated.setAuthenticated(false);
        SecurityContextHolder.getContext().setAuthentication(unauthenticated);
        assertThat(callers.current().admin()).isFalse();
    }

    @Test
    void aBlankOrMissingProfileNameFallsBackToTheNameOfTheLogin() {
        var properties = new TorgSystemInformationProperties();
        var authentication = new TestingAuthenticationToken("login-name", "n/a", "ROLE_ADMIN");

        assertThat(new CodexSystemInformationCallers(properties, auth -> java.util.Optional.of(" "))
                .authorName(authentication)).isEqualTo("login-name");
        assertThat(new CodexSystemInformationCallers(properties, auth -> java.util.Optional.of("Profile Name"))
                .authorName(authentication)).isEqualTo("Profile Name");
    }
}
