/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The rule of all other requests of the DCIS (ADR-064): a sign-in is needed, and a locked or closed profile reads but
 * writes nothing except the restore of the own profile and the sign-out.
 */
class InactiveProfileWritesTest {
    private static final UUID PROFILE = UUID.fromString("90000000-0000-4000-8000-0000000000f1");
    private final InactiveProfileWrites rule = new InactiveProfileWrites();

    private static Authentication user(final boolean active) {
        return new TestingAuthenticationToken("syn", "n/a", List.of(new SimpleGrantedAuthority("ROLE_HANDLER"),
                new UserProfileAuthority(PROFILE, active)));
    }

    private boolean granted(final Authentication authentication, final String method, final String path) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, "/ctx" + path);
        request.setContextPath("/ctx");
        return rule.authorize(() -> authentication, new RequestAuthorizationContext(request)).isGranted();
    }

    @Test
    void aSignInIsNeeded() {
        Authentication anonymous = new AnonymousAuthenticationToken("key", "anonymous",
                List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS")));

        assertThat(granted(anonymous, "GET", "/operative/new")).isFalse();
        assertThat(granted(null, "POST", "/operative/new")).isFalse();
    }

    @Test
    void anActiveProfileAndACallerWithoutProfileWrite() {
        assertThat(granted(user(true), "POST", "/operative/new")).isTrue();
        assertThat(granted(new TestingAuthenticationToken("syn", "n/a", "ROLE_ORGA"), "PUT", "/api/operative/x"))
                .isTrue();
    }

    @Test
    void anInactiveProfileReadsButWritesOnlyTheRestoreAndTheSignOut() {
        String restore = "/user-profile/" + PROFILE + "/restore";

        assertThat(granted(user(false), "GET", "/operative/new")).isTrue();
        assertThat(granted(user(false), "HEAD", "/operative")).isTrue();
        assertThat(granted(user(false), "POST", "/operative/new")).isFalse();
        assertThat(granted(user(false), "DELETE", "/api/operative/x")).isFalse();
        assertThat(granted(user(false), "POST", "/api/images")).isFalse();
        assertThat(granted(user(false), "POST", "/user-profile/" + PROFILE + "/blacklist/edit")).isFalse();
        assertThat(granted(user(false), "PUT", "/api/user-profile/" + PROFILE + "/blacklist")).isFalse();
        assertThat(granted(user(false), "POST", restore)).isTrue();
        assertThat(granted(user(false), "POST", "/api" + restore)).isTrue();
        assertThat(granted(user(false), "POST", "/logout")).isTrue();
    }
}
