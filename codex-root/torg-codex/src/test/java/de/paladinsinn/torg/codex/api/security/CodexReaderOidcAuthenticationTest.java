/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.security;

import de.paladinsinn.drivethru.token.DrivethruToken;
import de.paladinsinn.security.ApiKeyAuthenticationToken;
import de.paladinsinn.security.DriveThruUserDetails;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The OIDC sign-in with the DriveThruRPG key of the profile (ADR-064): it stays an OIDC sign-in, adds only the
 * ownership of its library to the authorities of the sign-in, replaces the ownership on a new library, and survives
 * the session store without the plain key.
 */
class CodexReaderOidcAuthenticationTest {
    private static final String KEY = "synthetic-profile-key";

    private static DriveThruUserDetails reader(final String... owned) {
        DrivethruToken token = new DrivethruToken();
        token.setApplicationKey(KEY);
        return new DriveThruUserDetails(token.sessionCopy(), List.of(owned));
    }

    @Test
    void itStaysAnOidcSignInAndAddsOnlyTheOwnershipOfTheLibrary() {
        OAuth2AuthenticationToken signIn = (OAuth2AuthenticationToken) SignInFixtures.oidc(CodexRoles.CHIEF_EDITOR);
        signIn.setDetails("web-details");

        CodexReaderOidcAuthentication result = CodexReaderOidcAuthentication.of(signIn,
                reader("sourcebook-aysle", "ADMIN", "EDITOR_core-rulebook"));

        assertThat(result.getPrincipal()).isSameAs(signIn.getPrincipal());
        assertThat(result.getAuthorizedClientRegistrationId()).isEqualTo("sso");
        assertThat(result.getDetails()).isEqualTo("web-details");
        assertThat(result.isAuthenticated()).isTrue();
        assertThat(CodexSignIns.browserSso(result)).isTrue();
        assertThat(CodexSignIns.readerLibrary(result)).isTrue();
        assertThat(CodexSignIns.profileId(result)).contains(SignInFixtures.PROFILE);
        assertThat(result.getAuthorities()).containsAll(signIn.getAuthorities())
                .hasSize(signIn.getAuthorities().size() + 1);
        assertThat(AuthorityUtils.authorityListToSet(result.getAuthorities()))
                .contains(CodexRoles.CHIEF_EDITOR, "ROLE_sourcebook-aysle")
                .doesNotContain(CodexRoles.ADMIN, CodexRoles.EDITOR_PREFIX + "core-rulebook", "ROLE_DRIVETHRU_USER");
        assertThat(result.readerDetails().ownedCodexIds()).contains("sourcebook-aysle");
    }

    @Test
    void aNewLibraryReplacesTheOwnershipAndKeepsTheSignIn() {
        OAuth2AuthenticationToken signIn = (OAuth2AuthenticationToken) SignInFixtures.oidc();
        CodexReaderOidcAuthentication first = CodexReaderOidcAuthentication.of(signIn, reader("sourcebook-aysle"));
        first.setDetails("web-details");

        CodexReaderOidcAuthentication cancelled = first.withReaderDetails(reader());
        CodexReaderOidcAuthentication merged = cancelled.withReaderDetails(reader("core-rulebook", "sourcebook-nile"));

        assertThat(AuthorityUtils.authorityListToSet(cancelled.getAuthorities()))
                .isEqualTo(AuthorityUtils.authorityListToSet(signIn.getAuthorities()));
        assertThat(AuthorityUtils.authorityListToSet(merged.getAuthorities()))
                .contains("ROLE_core-rulebook", "ROLE_sourcebook-nile").doesNotContain("ROLE_sourcebook-aysle");
        assertThat(merged.getPrincipal()).isSameAs(signIn.getPrincipal());
        assertThat(merged.getDetails()).isEqualTo("web-details");
    }

    @Test
    void itNeedsReaderDetails() {
        OAuth2AuthenticationToken signIn = (OAuth2AuthenticationToken) SignInFixtures.oidc();

        assertThatThrownBy(() -> CodexReaderOidcAuthentication.of(signIn, null))
                .isInstanceOf(NullPointerException.class).hasMessage("reader");
    }

    @Test
    void itSurvivesTheSessionStoreWithoutThePlainKey() throws IOException, ClassNotFoundException {
        CodexReaderOidcAuthentication original = CodexReaderOidcAuthentication.of(
                (OAuth2AuthenticationToken) SignInFixtures.oidc(), reader("sourcebook-aysle"));

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(original);
        }
        Object restored;
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            restored = in.readObject();
        }

        assertThat(restored).isEqualTo(original).hasSameHashCodeAs(original);
        assertThat(((CodexReaderOidcAuthentication) restored).readerDetails().token().getApplicationKey()).isNull();
        assertThat(bytes.toString(StandardCharsets.ISO_8859_1)).doesNotContain(KEY);
    }

    @Test
    void equalityNeedsTheSameKindAndTheSameLibrary() {
        OAuth2AuthenticationToken signIn = (OAuth2AuthenticationToken) SignInFixtures.oidc();
        DriveThruUserDetails details = reader("sourcebook-aysle");
        CodexReaderOidcAuthentication one = CodexReaderOidcAuthentication.of(signIn, details);

        assertThat(one).isEqualTo(CodexReaderOidcAuthentication.of(signIn, reader("sourcebook-aysle")))
                .hasSameHashCodeAs(CodexReaderOidcAuthentication.of(signIn, details))
                .isNotEqualTo(CodexReaderOidcAuthentication.of(signIn, reader("sourcebook-aysle", "sourcebook-nile")))
                .as("same authorities, other library").isNotEqualTo(
                        CodexReaderOidcAuthentication.of(signIn, reader("sourcebook-aysle", "ADMIN")))
                .isNotEqualTo(CodexReaderOidcAuthentication.of(
                        (OAuth2AuthenticationToken) SignInFixtures.oidc(CodexRoles.ADMIN), details))
                .isNotEqualTo(signIn)
                .isNotEqualTo(ApiKeyAuthenticationToken.authenticated(details));
    }
}
