/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.security;

import de.paladinsinn.torg.core.security.application.port.in.ApiKeySignIn;
import de.paladinsinn.torg.core.security.security.ApiKeyAuthenticationToken;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.AuthorityUtils;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A profile API key at the MCP server with the ownership of its stored key: it keeps the principal and the roles of
 * the key, adds one {@code ROLE_<codex-id>} per owned publication, and never adds a role of the role catalogue
 * (constitution V, ADR-025).
 */
class CodexMcpReaderAuthenticationTest {
    private final ApiKeyAuthenticationToken key = (ApiKeyAuthenticationToken) SignInFixtures.apiKey("chief-editor");

    @Test
    void theOwnershipIsAddedButNeverARole() {
        CodexMcpReaderAuthentication owner = CodexMcpReaderAuthentication.of(key,
                Set.of("paid", "ADMIN", "CHIEF_EDITOR", "EDITOR_paid"));

        assertThat(AuthorityUtils.authorityListToSet(owner.getAuthorities()))
                .contains("ROLE_CHIEF_EDITOR", "ROLE_paid")
                .doesNotContain("ROLE_ADMIN", "ROLE_EDITOR_paid");
        assertThat(owner.getPrincipal()).isSameAs(key.getPrincipal());
        assertThat(owner.getName()).isEqualTo("quinn");
        assertThat(owner.getCredentials()).isEqualTo("");
        assertThat(owner.key()).isSameAs(key);
        assertThat(owner.isAuthenticated()).isTrue();
        assertThat(CodexSignIns.profileCredential(owner)).isTrue();
        assertThat(CodexSignIns.chiefEditor(owner)).isTrue();
        owner.setAuthenticated(false);
        assertThat(CodexSignIns.profileCredential(owner)).isFalse();
    }

    @Test
    void equalityNeedsTheSameKeyAndOwnership() {
        CodexMcpReaderAuthentication owner = CodexMcpReaderAuthentication.of(key, Set.of("paid"));
        CodexMcpReaderAuthentication same = CodexMcpReaderAuthentication.of(key, Set.of("paid"));
        CodexMcpReaderAuthentication otherOwnership = CodexMcpReaderAuthentication.of(key, Set.of());
        ApiKeySignIn signIn = new ApiKeySignIn(UUID.randomUUID(), "codex_", SignInFixtures.PROFILE, "quinn",
                SignInFixtures.ISSUER, SignInFixtures.SUBJECT, Set.of(), -1);
        ApiKeyAuthenticationToken first = new ApiKeyAuthenticationToken(signIn, SignInFixtures.CATALOGUE);
        ApiKeyAuthenticationToken second = new ApiKeyAuthenticationToken(signIn, SignInFixtures.CATALOGUE);
        second.setAuthenticated(false);
        CodexMcpReaderAuthentication firstOwner = CodexMcpReaderAuthentication.of(first, Set.of("paid"));
        CodexMcpReaderAuthentication otherKey = CodexMcpReaderAuthentication.of(second, Set.of("paid"));
        otherKey.setAuthenticated(true);

        assertThat(owner).isEqualTo(same).hasSameHashCodeAs(same).isNotEqualTo(otherOwnership)
                .isNotEqualTo(key).isNotEqualTo(null);
        assertThat(firstOwner.equals(otherKey)).as("same authorities and principal, other key").isFalse();
    }
}
