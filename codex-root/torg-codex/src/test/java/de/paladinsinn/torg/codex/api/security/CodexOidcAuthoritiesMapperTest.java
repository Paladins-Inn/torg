/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.security;

import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.authority.mapping.GrantedAuthoritiesMapper;

import java.time.Clock;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The OIDC sign-in of the Torg Codex maps the authorities with the login mapper of torg-security and reads the
 * DriveThruRPG key of the active profile for the asynchronous library load (ADR-064); the mapper itself never loads the
 * library, and a profile that cannot be read yields no key.
 */
class CodexOidcAuthoritiesMapperTest {
    private static final String KEY = "synthetic-drivethru-key";

    private final UserProfileQuery query = mock(UserProfileQuery.class);

    private CodexOidcAuthoritiesMapper mapper(final Collection<GrantedAuthority> mapped) {
        GrantedAuthoritiesMapper profiles = authorities -> mapped;
        return new CodexOidcAuthoritiesMapper(profiles, query);
    }

    private static List<GrantedAuthority> signedIn(final String... roles) {
        List<GrantedAuthority> authorities = new java.util.ArrayList<>(SignInFixtures.authorities(true, roles));
        authorities.add(SignInFixtures.oidcUserAuthority());
        return authorities;
    }

    private static Authentication signIn(final Collection<GrantedAuthority> authorities) {
        return new TestingAuthenticationToken("quinn", null, List.copyOf(authorities));
    }

    private static UserProfile profile(final String key, final boolean locked) {
        UserProfile profile = UserProfile.newFor(SignInFixtures.PROFILE,
                new UserProfile.Identity(SignInFixtures.ISSUER, SignInFixtures.SUBJECT), "quinn", null, null,
                Set.of(), null, Clock.systemUTC());
        profile = key == null ? profile : profile.withDriveThruRpgApiKey(key, Clock.systemUTC());
        return locked ? profile.lock(Clock.systemUTC()) : profile;
    }

    @Test
    void theAuthoritiesAreThoseOfTheProfileMapperWithoutOwnership() {
        List<GrantedAuthority> mapped = signedIn(CodexRoles.CHIEF_EDITOR);

        var result = mapper(mapped).mapAuthorities(List.of());

        assertThat(result).isSameAs(mapped);
        assertThat(AuthorityUtils.authorityListToSet(result)).noneMatch(a -> a.startsWith("ROLE_sourcebook"));
        verifyNoInteractions(query);
    }

    @Test
    void storedKeyOfTheActiveProfileIsRead() {
        when(query.findOwn(any())).thenReturn(Optional.of(profile(KEY, false)));

        assertThat(mapper(List.of()).storedKey(signIn(signedIn(CodexRoles.CHIEF_EDITOR)))).contains(KEY);

        ArgumentCaptor<SecurityCaller> caller = ArgumentCaptor.forClass(SecurityCaller.class);
        verify(query).findOwn(caller.capture());
        assertThat(caller.getValue().profileId()).isEqualTo(SignInFixtures.PROFILE);
        assertThat(caller.getValue().subject()).isEqualTo(SignInFixtures.SUBJECT);
        assertThat(caller.getValue().issuer()).isEqualTo(SignInFixtures.ISSUER);
    }

    @Test
    void profileWithoutKeyOrLockedProfileHasNoKey() {
        for (UserProfile profile : List.of(profile(null, false), profile(KEY, true), profile(" ", false))) {
            when(query.findOwn(any())).thenReturn(Optional.of(profile));

            assertThat(mapper(List.of()).storedKey(signIn(signedIn()))).isEmpty();
        }
        when(query.findOwn(any())).thenReturn(Optional.empty());
        assertThat(mapper(List.of()).storedKey(signIn(signedIn()))).isEmpty();
    }

    @Test
    void unreadableProfileHasNoKey() {
        when(query.findOwn(any())).thenThrow(new IllegalStateException("database down " + KEY));

        assertThat(mapper(List.of()).storedKey(signIn(signedIn()))).isEmpty();
    }

    @Test
    void signInWithoutProfileOrWithoutIdTokenHasNoKey() {
        List<GrantedAuthority> withoutProfile = List.of(new SimpleGrantedAuthority(CodexRoles.CHIEF_EDITOR),
                SignInFixtures.oidcUserAuthority());
        List<GrantedAuthority> withoutIdToken = List.of(new UserProfileAuthority(SignInFixtures.PROFILE));

        assertThat(mapper(List.of()).storedKey(signIn(withoutProfile))).isEmpty();
        assertThat(mapper(List.of()).storedKey(signIn(withoutIdToken))).isEmpty();
        verifyNoInteractions(query);
    }
}
