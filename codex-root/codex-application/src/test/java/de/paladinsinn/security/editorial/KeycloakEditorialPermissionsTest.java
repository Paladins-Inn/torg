/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security.editorial;

import de.paladinsinn.torg.codex.application.port.out.EditorialIdentityPort;
import de.paladinsinn.torg.codex.domain.access.EditorialScope;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.AUDIENCE;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.ISSUER;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.SUBJECT;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.accessToken;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.browserLogin;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.longAgo;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.roles;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.soon;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Verifies role extraction, eligibility, and effective grants of {@link KeycloakEditorialPermissions}: the roles of
 * the Keycloak groups grant reading and writing alike (ADR-025).
 */
class KeycloakEditorialPermissionsTest {

    private static final String CHIEF = "ROLE_CHIEF_EDITOR";
    private static final String CORE_EDITOR = "ROLE_EDITOR_core-rulebook";
    private static final String ORRORSH_EDITOR = "ROLE_EDITOR_sourcebook-orrorsh";

    private final EditorialIdentityPort identities = mock(EditorialIdentityPort.class);
    private final UUID editor = UUID.randomUUID();
    private KeycloakEditorialPermissions permissions;

    @BeforeEach
    void setUp() {
        permissions = new KeycloakEditorialPermissions(EditorialSecurityFixtures.provider(mock(JwtDecoder.class)),
                identities, new EditorialRoleGroups(null, "torg-codex"));
        when(identities.resolveActive(ISSUER, SUBJECT, "editor")).thenReturn(Optional.of(editor));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    // ---- roles ---------------------------------------------------------------------------------------------------

    @Test
    void rolesAreTakenOnlyFromTheRoleGroups() {
        Map<String, Object> claims = Map.of("groups", Arrays.asList("/torg-codex/chief-editor",
                "/torg-codex/editors/core-rulebook", "/torg-codex/editors/core-rulebook", "/torg-codex/admin",
                "/dcis/admin", Boolean.TRUE),
                "resource_access", Map.of(AUDIENCE, Map.of("roles", List.of("ROLE_EDITOR_foreign"))));

        assertThat(permissions.roles(claims)).extracting(GrantedAuthority::getAuthority)
                .containsExactly(CHIEF, CORE_EDITOR);
    }

    @Test
    void malformedGroupClaimsGrantNothing() {
        assertThat(permissions.roles(Map.of())).isEmpty();
        assertThat(permissions.roles(Map.of("groups", "/torg-codex/chief-editor"))).isEmpty();
        assertThat(permissions.roles(Map.of("resource_access", Map.of(AUDIENCE, Map.of("roles", List.of(CHIEF))))))
                .isEmpty();
    }

    // ---- current editor ------------------------------------------------------------------------------------------

    @Test
    void currentEditorResolvesTheVerifiedBearerIdentity() {
        SecurityContextHolder.getContext().setAuthentication(bearer(accessToken(), CORE_EDITOR));

        assertThat(permissions.currentEditor()).contains(editor);
    }

    @Test
    void currentEditorResolvesTheVerifiedBrowserIdentity() {
        SecurityContextHolder.getContext().setAuthentication(browserLogin(soon(), CHIEF));

        assertThat(permissions.currentEditor()).contains(editor);
    }

    @Test
    void currentEditorIsEmptyWithoutValidCredentials() {
        assertThat(permissions.currentEditor()).isEmpty();

        SecurityContextHolder.getContext().setAuthentication(browserLogin(Instant.now().minusSeconds(1), CHIEF));
        assertThat(permissions.currentEditor()).isEmpty();

        SecurityContextHolder.getContext().setAuthentication(bearer(accessToken(b -> b
                .issuedAt(longAgo()).expiresAt(Instant.now().minusSeconds(1))), CHIEF));
        assertThat(permissions.currentEditor()).isEmpty();

        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("u", "p", CHIEF));
        assertThat(permissions.currentEditor()).isEmpty();
        verify(identities, never()).resolveActive(anyString(), anyString(), any());
    }

    // ---- eligibility ---------------------------------------------------------------------------------------------

    @Test
    void chiefsAreEligibleWithoutCodexIds() {
        var eligible = permissions.eligible(bearer(accessToken(), CHIEF, CORE_EDITOR));

        assertThat(eligible.chief()).isTrue();
        assertThat(eligible.codexIds()).isEmpty();
    }

    @Test
    void scopedEditorsAreEligibleForThePublicationsOfTheirRoles() {
        var eligible = permissions.eligible(bearer(accessToken(), CORE_EDITOR, ORRORSH_EDITOR, "ROLE_ADMIN"));

        assertThat(eligible.chief()).isFalse();
        assertThat(eligible.codexIds()).containsExactlyInAnyOrder("core-rulebook", "sourcebook-orrorsh");
        assertThatThrownBy(() -> eligible.codexIds().add("sourcebook-tharkold"))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void callersWithoutEditorialRolesAreDeniedBeforeIdentityResolution() {
        assertThatThrownBy(() -> permissions.eligible(bearer(accessToken(), "ROLE_ADMIN")))
                .isInstanceOf(AccessDeniedException.class);
        verify(identities, never()).resolveActive(anyString(), anyString(), any());
    }

    @Test
    void closedAccountsAreDenied() {
        when(identities.resolveActive(ISSUER, SUBJECT, "editor")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> permissions.eligible(bearer(accessToken(), CHIEF)))
                .isInstanceOf(AccessDeniedException.class).hasMessage("Editorial access denied");
        assertThatThrownBy(() -> permissions.eligible(bearer(accessToken(), CORE_EDITOR)))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void expiredCredentialsAreDenied() {
        assertThatThrownBy(() -> permissions.eligible(browserLogin(Instant.now().minusSeconds(1), CHIEF)))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> permissions.eligible(bearer(accessToken(b -> b
                .issuedAt(longAgo()).expiresAt(Instant.now().minusSeconds(1))), CORE_EDITOR)))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> permissions.eligible(null)).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void chiefReflectsTheCurrentCaller() {
        SecurityContextHolder.getContext().setAuthentication(bearer(accessToken(), CHIEF));
        assertThat(permissions.chief()).isTrue();

        SecurityContextHolder.getContext().setAuthentication(bearer(accessToken(), CORE_EDITOR));
        assertThat(permissions.chief()).isFalse();
    }

    // ---- effective grants ----------------------------------------------------------------------------------------

    @Test
    void chiefsAreGrantedEverything() {
        SecurityContextHolder.getContext().setAuthentication(bearer(accessToken(), CHIEF, CORE_EDITOR));

        assertThat(permissions.current()).isEqualTo(new EditorialScope.Grants(true, Set.of()));
    }

    @Test
    void anEditorOfOnePublicationIsGrantedThatPublicationOnly() {
        SecurityContextHolder.getContext().setAuthentication(bearer(accessToken(), CORE_EDITOR));

        var grants = permissions.current();

        assertThat(grants).isEqualTo(new EditorialScope.Grants(false, Set.of("core-rulebook")));
        assertThat(grants.publicationIds()).doesNotContain("sourcebook-orrorsh");
    }

    @Test
    void browserGrantsComeFromTheRolesOfTheSession() {
        SecurityContextHolder.getContext().setAuthentication(browserLogin(soon(), CORE_EDITOR, ORRORSH_EDITOR));

        assertThat(permissions.current()).isEqualTo(new EditorialScope.Grants(false,
                Set.of("core-rulebook", "sourcebook-orrorsh")));
    }

    @Test
    void callersWithoutEditorialStandingGetNoGrants() {
        SecurityContextHolder.getContext().setAuthentication(bearer(accessToken(), "ROLE_ADMIN"));
        assertThatThrownBy(() -> permissions.current()).isInstanceOf(AccessDeniedException.class);

        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("u", "p", CHIEF));
        assertThatThrownBy(() -> permissions.current()).isInstanceOf(AccessDeniedException.class);

        SecurityContextHolder.clearContext();
        assertThatThrownBy(() -> permissions.current()).isInstanceOf(AccessDeniedException.class);
    }

    private static Authentication bearer(Jwt jwt, String... roles) {
        return new JwtAuthenticationToken(jwt, roles(roles));
    }
}
