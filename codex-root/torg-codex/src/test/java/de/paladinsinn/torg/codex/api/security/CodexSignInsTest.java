/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.security;

import de.paladinsinn.security.ApiKeyAuthenticationToken;
import de.paladinsinn.security.DriveThruUserDetails;
import de.paladinsinn.drivethru.token.DrivethruToken;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The sign-ins of the one security context (ADR-064): only profile credentials reach the editorial grants, the roles of
 * the catalogue are no ownership, and a DriveThruRPG sign-in never counts as an editor.
 */
class CodexSignInsTest {
    private final ProfileEditorialPermissions permissions = new ProfileEditorialPermissions();

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void rolesAreRecognizedAndNoOwnership() {
        assertThat(CodexRoles.isRole(CodexRoles.ADMIN)).isTrue();
        assertThat(CodexRoles.isRole(CodexRoles.CHIEF_EDITOR)).isTrue();
        assertThat(CodexRoles.isRole("ROLE_EDITOR_core-rulebook")).isTrue();
        assertThat(CodexRoles.isRole("ROLE_core-rulebook")).isFalse();
        assertThat(CodexRoles.isRole(null)).isFalse();
    }

    @Test
    void oidcSignInIsABrowserProfileCredential() {
        Authentication oidc = SignInFixtures.oidc(CodexRoles.ADMIN, CodexRoles.CHIEF_EDITOR);

        assertThat(CodexSignIns.browserSso(oidc)).isTrue();
        assertThat(CodexSignIns.profileCredential(oidc)).isTrue();
        assertThat(CodexSignIns.profileId(oidc)).contains(SignInFixtures.PROFILE);
        assertThat(CodexSignIns.admin(oidc)).isTrue();
        assertThat(CodexSignIns.chiefEditor(oidc)).isTrue();
        assertThat(CodexSignIns.editorial(oidc)).isTrue();
        assertThat(CodexSignIns.signedIn(oidc)).isTrue();
        assertThat(CodexSignIns.userName(oidc)).isEqualTo("quinn");
    }

    @Test
    void bearerTokenAndProfileApiKeyAreProfileCredentialsButNoBrowserSignIn() {
        for (Authentication credential : List.of(SignInFixtures.bearer("ROLE_EDITOR_core-rulebook"),
                SignInFixtures.apiKey("editors/core-rulebook"))) {
            assertThat(CodexSignIns.browserSso(credential)).isFalse();
            assertThat(CodexSignIns.profileCredential(credential)).isTrue();
            assertThat(CodexSignIns.editorial(credential)).isTrue();
            assertThat(CodexSignIns.chiefEditor(credential)).isFalse();
            assertThat(CodexSignIns.admin(credential)).isFalse();
        }
    }

    @Test
    void onlyAnAuthenticatedSignInWithReaderDetailsCarriesALibrary() {
        DriveThruUserDetails details = new DriveThruUserDetails(new DrivethruToken(), List.of("core-rulebook"));
        Authentication driveThru = ApiKeyAuthenticationToken.authenticated(details);
        Authentication oidcWithKey = CodexReaderOidcAuthentication.of(
                (org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken)
                        SignInFixtures.oidc(), details);
        Authentication rawKey = ApiKeyAuthenticationToken.unauthenticated("raw-key");
        ApiKeyAuthenticationToken forged = ApiKeyAuthenticationToken.unauthenticated("raw-key");
        forged.setAuthenticated(true);

        assertThat(CodexSignIns.readerLibrary(driveThru)).isTrue();
        assertThat(CodexSignIns.readerLibrary(oidcWithKey)).isTrue();
        assertThat(CodexSignIns.browserSso(oidcWithKey)).as("still an OIDC sign-in").isTrue();
        assertThat(CodexSignIns.readerLibrary(rawKey)).isFalse();
        assertThat(CodexSignIns.readerLibrary(forged)).isFalse();
        assertThat(CodexSignIns.readerLibrary(SignInFixtures.oidc())).isFalse();
        assertThat(CodexSignIns.readerLibrary(null)).isFalse();
    }

    @Test
    void driveThruAnonymousAndOtherSignInsAreNoProfileCredentials() {
        Authentication driveThru = ApiKeyAuthenticationToken.authenticated(
                new DriveThruUserDetails(new DrivethruToken(), List.of("core-rulebook")));
        Authentication anonymous = new AnonymousAuthenticationToken("k", "anon",
                AuthorityUtils.createAuthorityList("ROLE_core-rulebook"));
        Authentication testing = new TestingAuthenticationToken("x", null, CodexRoles.CHIEF_EDITOR);
        testing.setAuthenticated(true);
        Authentication plain = SignInFixtures.plainOAuth2(CodexRoles.CHIEF_EDITOR);
        Authentication unauthenticatedBearer = SignInFixtures.bearer(CodexRoles.CHIEF_EDITOR);
        unauthenticatedBearer.setAuthenticated(false);

        for (Authentication other : java.util.Arrays.asList(driveThru, anonymous, testing, plain,
                unauthenticatedBearer, null)) {
            assertThat(CodexSignIns.profileCredential(other)).as("%s", other).isFalse();
            assertThat(CodexSignIns.profileId(other)).isEmpty();
            assertThat(CodexSignIns.editorial(other)).isFalse();
            assertThat(CodexSignIns.admin(other)).isFalse();
            assertThat(CodexSignIns.chiefEditor(other)).isFalse();
        }
        assertThat(CodexSignIns.signedIn(driveThru)).isTrue();
        assertThat(CodexSignIns.signedIn(anonymous)).isFalse();
        assertThat(CodexSignIns.signedIn(null)).isFalse();
        assertThat(CodexSignIns.signedIn(new TestingAuthenticationToken("x", null))).isFalse();
    }

    @Test
    void unauthenticatedCredentialsAndAuthoritiesWithoutNameCountForNothing() {
        Authentication oidc = SignInFixtures.oidc(CodexRoles.CHIEF_EDITOR);
        oidc.setAuthenticated(false);
        Authentication key = SignInFixtures.apiKey("chief-editor");
        key.setAuthenticated(false);
        assertThat(CodexSignIns.browserSso(oidc)).isFalse();
        assertThat(CodexSignIns.profileCredential(key)).isFalse();

        List<org.springframework.security.core.GrantedAuthority> unnamed = new java.util.ArrayList<>(
                SignInFixtures.authorities(true, "ROLE_EDITOR_core-rulebook"));
        unnamed.add(() -> null);
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "none").subject(SignInFixtures.SUBJECT).build();
        Authentication bearer = new JwtAuthenticationToken(jwt, unnamed, "quinn");
        assertThat(CodexSignIns.editorial(bearer)).isTrue();
        SecurityContextHolder.getContext().setAuthentication(bearer);
        assertThat(permissions.current().publicationIds()).containsExactly("core-rulebook");

        List<org.springframework.security.core.GrantedAuthority> onlyUnnamed = new java.util.ArrayList<>(
                SignInFixtures.authorities(true));
        onlyUnnamed.add(() -> null);
        assertThat(CodexSignIns.editorial(new JwtAuthenticationToken(jwt, onlyUnnamed, "quinn"))).isFalse();
    }

    @Test
    void credentialWithoutProfileGetsNoEditorialGrants() {
        Authentication oidc = SignInFixtures.oidc(Map.of(), false, CodexRoles.CHIEF_EDITOR);

        assertThat(CodexSignIns.browserSso(oidc)).isTrue();
        assertThat(CodexSignIns.editorial(oidc)).isFalse();
        assertThat(CodexSignIns.chiefEditor(oidc)).isFalse();
    }

    @Test
    void userNameFallsBackToTheFullNameAndThePrincipalName() {
        assertThat(CodexSignIns.userName(SignInFixtures.oidc(Map.of("name", "Quinn Q"), true))).isEqualTo("Quinn Q");
        assertThat(CodexSignIns.userName(SignInFixtures.oidc(Map.of("preferred_username", " ", "name", " "), true)))
                .isEqualTo(SignInFixtures.SUBJECT);
        assertThat(CodexSignIns.userName(SignInFixtures.bearer())).isEqualTo("quinn");
    }

    @Test
    void chiefEditorIsGrantedEveryRecord() {
        SecurityContextHolder.getContext().setAuthentication(SignInFixtures.oidc(CodexRoles.CHIEF_EDITOR,
                "ROLE_EDITOR_core-rulebook"));

        assertThat(permissions.current().chief()).isTrue();
        assertThat(permissions.current().publicationIds()).isEmpty();
        assertThat(permissions.currentEditor()).contains(SignInFixtures.PROFILE);
    }

    @Test
    void editorIsGrantedExactlyThePublicationsOfTheGroups() {
        SecurityContextHolder.getContext().setAuthentication(SignInFixtures.bearer("ROLE_EDITOR_core-rulebook",
                "ROLE_EDITOR_", "ROLE_sourcebook-aysle", CodexRoles.ADMIN));

        assertThat(permissions.current().chief()).isFalse();
        assertThat(permissions.current().publicationIds()).isEqualTo(Set.of("core-rulebook"));
    }

    @Test
    void ownershipAdminRoleAndDriveThruSignInAreNoEditorialGrant() {
        for (Authentication caller : List.of(SignInFixtures.oidc("ROLE_core-rulebook"),
                SignInFixtures.oidc(CodexRoles.ADMIN),
                ApiKeyAuthenticationToken.authenticated(new DriveThruUserDetails(new DrivethruToken(),
                        List.of("core-rulebook"))))) {
            SecurityContextHolder.getContext().setAuthentication(caller);

            assertThatThrownBy(permissions::current).isInstanceOf(
                    org.springframework.security.access.AccessDeniedException.class);
            assertThat(permissions.currentEditor()).isEmpty();
        }
        SecurityContextHolder.clearContext();
        assertThat(permissions.currentEditor()).isEmpty();
        assertThat(ProfileEditorialPermissions.denied()).hasMessage("Editorial access denied");
    }
}
