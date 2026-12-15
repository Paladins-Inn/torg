/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.observability.session;

import de.paladinsinn.security.ApiKeyAuthenticationToken;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextImpl;

import static org.assertj.core.api.Assertions.assertThat;

class SessionKindTest {

    static SecurityContext reader() {
        return new SecurityContextImpl(ApiKeyAuthenticationToken.unauthenticated("key"));
    }

    static SecurityContext editorial() {
        return new SecurityContextImpl(UsernamePasswordAuthenticationToken.authenticated("editor", null,
                AuthorityUtils.NO_AUTHORITIES));
    }

    @Test
    void sessionWithoutAttributesIsFreeTier() {
        var kind = SessionKind.of(null, null);

        assertThat(kind.freeTier()).isTrue();
        assertThat(kind.apiKey()).isFalse();
        assertThat(kind.oidc()).isFalse();
    }

    @Test
    void readerContextWithApiKeyTokenIsApiKey() {
        var kind = SessionKind.of(reader(), null);

        assertThat(kind.apiKey()).isTrue();
        assertThat(kind.oidc()).isFalse();
        assertThat(kind.freeTier()).isFalse();
    }

    @Test
    void editorialContextIsOidc() {
        var kind = SessionKind.of(null, editorial());

        assertThat(kind.oidc()).isTrue();
        assertThat(kind.apiKey()).isFalse();
        assertThat(kind.freeTier()).isFalse();
    }

    @Test
    void sessionWithBothSignInsIsBoth() {
        var kind = SessionKind.of(reader(), editorial());

        assertThat(kind.apiKey()).isTrue();
        assertThat(kind.oidc()).isTrue();
        assertThat(kind.freeTier()).isFalse();
    }

    @Test
    void foreignAttributeTypesAreIgnored() {
        var kind = SessionKind.of("not a context", 42);

        assertThat(kind.freeTier()).isTrue();
    }

    @Test
    void emptyAndNonApiKeyReaderContextsAreFreeTier() {
        assertThat(SessionKind.of(new SecurityContextImpl(), new SecurityContextImpl()).freeTier()).isTrue();
        assertThat(SessionKind.of(editorial(), null).apiKey()).isFalse();
    }

    @Test
    void anonymousAndUnauthenticatedEditorialContextsAreNotOidc() {
        var anonymous = new SecurityContextImpl(new AnonymousAuthenticationToken("k", "anon",
                AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));
        var unauthenticated = new SecurityContextImpl(UsernamePasswordAuthenticationToken.unauthenticated("u", "p"));

        assertThat(SessionKind.of(null, anonymous).oidc()).isFalse();
        assertThat(SessionKind.of(null, unauthenticated).oidc()).isFalse();
    }

    @Test
    void countsAccumulateWithoutBeingTheSumOfTheKinds() {
        var counts = SessionCounts.EMPTY
                .plus(new SessionKind(false, false))
                .plus(new SessionKind(true, false))
                .plus(new SessionKind(false, true))
                .plus(new SessionKind(true, true));

        assertThat(counts).isEqualTo(new SessionCounts(4, 1, 2, 2));
    }
}
