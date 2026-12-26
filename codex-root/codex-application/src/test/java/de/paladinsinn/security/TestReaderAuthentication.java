/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security;

import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.io.Serial;
import java.util.ArrayList;
import java.util.List;

/**
 * A reader sign-in of another kind than the key sign-in, like the OpenID Connect sign-in with the key of the profile of
 * the Torg Codex: the authority {@code SSO} of the sign-in plus the ownership of the reader details.
 */
final class TestReaderAuthentication extends AbstractAuthenticationToken implements DriveThruReaderAuthentication {
    @Serial
    private static final long serialVersionUID = 1L;
    static final String SIGN_IN_AUTHORITY = "SSO";

    private final transient DriveThruUserDetails reader;

    TestReaderAuthentication(final DriveThruUserDetails reader) {
        super(authorities(reader));
        this.reader = reader;
        setAuthenticated(true);
    }

    @Override
    public DriveThruUserDetails readerDetails() {
        return reader;
    }

    @Override
    public TestReaderAuthentication withReaderDetails(final DriveThruUserDetails details) {
        return new TestReaderAuthentication(details);
    }

    @Override
    public Object getCredentials() {
        return null;
    }

    @Override
    public Object getPrincipal() {
        return "sso-user";
    }

    private static List<GrantedAuthority> authorities(final DriveThruUserDetails reader) {
        List<GrantedAuthority> result = new ArrayList<>();
        result.add(new SimpleGrantedAuthority(SIGN_IN_AUTHORITY));
        if (reader != null) {
            reader.ownedCodexIds().stream().map(id -> new SimpleGrantedAuthority("ROLE_" + id)).forEach(result::add);
        }
        return result;
    }
}
