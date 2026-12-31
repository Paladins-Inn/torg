/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.security;

import de.paladinsinn.drivethru.token.DrivethruToken;
import de.paladinsinn.security.ApiKeyAuthenticationToken;
import de.paladinsinn.security.DriveThruUserDetails;
import de.paladinsinn.torg.core.mcp.api.McpCaller;
import de.paladinsinn.torg.core.mcp.api.McpCallerKind;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.Authentication;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The callers of the MCP server of the Torg Codex: the policies copy the rules of the admin chains, the DriveThruRPG
 * key is a caller of its own without a profile, and the profile API key keeps its kind with the ownership of its
 * stored key (ADR-025, ADR-064, ADR-070).
 */
class CodexMcpCallersTest {
    private static McpCaller caller(final Authentication authentication) {
        return new McpCaller(McpCallerKind.OIDC, authentication, "profile:x");
    }

    private static final McpCaller ANONYMOUS = new McpCaller(McpCallerKind.ANONYMOUS, null, "anonymous:x");

    @Test
    void thePoliciesCopyTheRulesOfTheAdminChains() {
        Authentication chief = SignInFixtures.bearer("ROLE_CHIEF_EDITOR");
        Authentication editor = SignInFixtures.apiKey("editors/core");
        Authentication admin = SignInFixtures.bearer("ROLE_ADMIN");
        Authentication reader = driveThru();

        assertThat(CodexMcpCallers.editorial().permits(caller(chief))).isTrue();
        assertThat(CodexMcpCallers.editorial().permits(caller(editor))).isTrue();
        assertThat(CodexMcpCallers.editorial().permits(caller(admin))).isFalse();
        assertThat(CodexMcpCallers.editorial().permits(caller(reader))).isFalse();
        assertThat(CodexMcpCallers.editorial().permits(ANONYMOUS)).isFalse();
        assertThat(CodexMcpCallers.admin().permits(caller(admin))).isTrue();
        assertThat(CodexMcpCallers.admin().permits(caller(chief))).isFalse();
        assertThat(CodexMcpCallers.chiefEditorOrAdmin().permits(caller(chief))).isTrue();
        assertThat(CodexMcpCallers.chiefEditorOrAdmin().permits(caller(admin))).isTrue();
        assertThat(CodexMcpCallers.chiefEditorOrAdmin().permits(caller(editor))).isFalse();
        assertThat(List.of(CodexMcpCallers.editorial().name(), CodexMcpCallers.admin().name(),
                CodexMcpCallers.chiefEditorOrAdmin().name())).containsExactly(CodexMcpCallers.EDITORIAL,
                CodexMcpCallers.ADMIN, CodexMcpCallers.CHIEF_EDITOR_OR_ADMIN);
    }

    @Test
    void aReaderOwnerOfTheMcpIsAProfileCallerWithItsKind() {
        var key = (de.paladinsinn.torg.core.security.security.ApiKeyAuthenticationToken) SignInFixtures.apiKey(
                "chief-editor");
        CodexMcpReaderAuthentication owner = CodexMcpReaderAuthentication.of(key, Set.of("paid"));

        McpCaller caller = CodexMcpCallers.classifier().classify(owner).orElseThrow();

        assertThat(caller.kind()).isEqualTo(McpCallerKind.API_KEY);
        assertThat(caller.rateKey()).isEqualTo("profile:" + SignInFixtures.PROFILE);
        assertThat(caller.activeProfileId()).contains(SignInFixtures.PROFILE);
        assertThat(CodexMcpCallers.editorial().permits(caller)).isTrue();
    }

    @Test
    void theDriveThruKeyIsACallerWithoutAProfileAndWithoutItsCustomerNumber() {
        McpCaller caller = CodexMcpCallers.classifier().classify(driveThru()).orElseThrow();

        assertThat(caller.kind()).isEqualTo(McpCallerKind.DRIVETHRU_KEY);
        assertThat(caller.rateKey()).startsWith("drivethru:").doesNotContain("4711");
        assertThat(caller.activeProfileId()).isEmpty();
    }

    @Test
    void otherAuthenticationsAreLeftToTorgMcp() {
        assertThat(CodexMcpCallers.classifier().classify(SignInFixtures.bearer())).isEmpty();
        assertThat(CodexMcpCallers.classifier().classify(ApiKeyAuthenticationToken.unauthenticated("key"))).isEmpty();
        assertThat(UserProfileAuthority.activeProfileId(SignInFixtures.bearer().getAuthorities())).isPresent();
    }

    private static Authentication driveThru() {
        DrivethruToken token = new DrivethruToken();
        token.setCustomerId("4711");
        return ApiKeyAuthenticationToken.authenticated(new DriveThruUserDetails(token, List.of("paid")));
    }
}
