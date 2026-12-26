/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.security;

import de.paladinsinn.security.DriveThruReaderAuthentication;
import de.paladinsinn.security.DriveThruUserDetails;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.OAuth2User;

import java.io.Serial;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * An OpenID Connect (OIDC) sign-in whose user profile holds a DriveThruRPG API key (ADR-064). It stays an OIDC sign-in
 * ({@link CodexSignIns#browserSso}) with the principal, the registration, and the authorities of the sign-in, and it
 * carries the DriveThruRPG library like the sign-in with the key ({@link DriveThruReaderAuthentication}). The library
 * sync, the reload, the cancel, and the merge of the DriveThruRPG sign-in therefore work for it unchanged (ADR-023).
 *
 * <p>Its authorities are the authorities of the OIDC sign-in plus one {@code ROLE_<codex-id>} per owned publication of
 * the reader details, so the censoring keeps deciding only on these authorities (constitution V). An owned id that
 * looks like a role of the role catalogue is never added: editorial roles never come from ownership (ADR-025).</p>
 *
 * <p>It lives in the HTTP session (Spring Session), so it is serializable with a fixed {@code serialVersionUID}; the
 * reader details hold only the key-free {@code DrivethruToken#sessionCopy()}.</p>
 */
public final class CodexReaderOidcAuthentication extends OAuth2AuthenticationToken
        implements DriveThruReaderAuthentication {
    @Serial
    private static final long serialVersionUID = 1L;
    private static final String ROLE_PREFIX = "ROLE_";

    /** The authorities of the OIDC sign-in, without the ownership of the library. */
    private final List<GrantedAuthority> signInAuthorities;
    private final DriveThruUserDetails reader;

    private CodexReaderOidcAuthentication(final OAuth2User principal, final List<GrantedAuthority> signInAuthorities,
                                          final String registrationId, final DriveThruUserDetails reader) {
        super(principal, authorities(signInAuthorities, reader), registrationId);
        this.signInAuthorities = signInAuthorities;
        this.reader = reader;
    }

    /**
     * Creates the OIDC sign-in with the DriveThruRPG library of a reader.
     *
     * @param signIn the OIDC sign-in; the library of an earlier reader sign-in is replaced
     * @param reader the reader details of the DriveThruRPG key of the profile
     * @return the authenticated sign-in with the ownership of the library
     */
    public static CodexReaderOidcAuthentication of(final OAuth2AuthenticationToken signIn,
                                                   final DriveThruUserDetails reader) {
        Objects.requireNonNull(reader, "reader");
        List<GrantedAuthority> base = signIn instanceof CodexReaderOidcAuthentication earlier
                ? earlier.signInAuthorities
                : List.copyOf(signIn.getAuthorities());
        CodexReaderOidcAuthentication result = new CodexReaderOidcAuthentication(signIn.getPrincipal(), base,
                signIn.getAuthorizedClientRegistrationId(), reader);
        result.setDetails(signIn.getDetails());
        return result;
    }

    @Override
    public DriveThruUserDetails readerDetails() {
        return reader;
    }

    @Override
    public CodexReaderOidcAuthentication withReaderDetails(final DriveThruUserDetails details) {
        return of(this, details);
    }

    /**
     * Two sign-ins are equal if they are equal OIDC sign-ins with the same owned publications; the DriveThruRPG token
     * has no value equality.
     */
    @Override
    public boolean equals(final Object other) {
        return other instanceof CodexReaderOidcAuthentication that && super.equals(other)
                && reader.ownedCodexIds().equals(that.reader.ownedCodexIds());
    }

    @Override
    public int hashCode() {
        return Objects.hash(super.hashCode(), reader.ownedCodexIds());
    }

    private static List<GrantedAuthority> authorities(final List<GrantedAuthority> signInAuthorities,
                                                      final DriveThruUserDetails reader) {
        Set<GrantedAuthority> result = new LinkedHashSet<>(signInAuthorities);
        reader.ownedCodexIds().stream().map(id -> ROLE_PREFIX + id).filter(role -> !CodexRoles.isRole(role))
                .map(SimpleGrantedAuthority::new).forEach(result::add);
        return List.copyOf(result);
    }
}
