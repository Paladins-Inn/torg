/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.security;

import de.paladinsinn.drivethru.token.DrivethruToken;
import de.paladinsinn.security.ApiKeyAuthenticationToken;
import de.paladinsinn.security.DriveThruUserDetails;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.TestingAuthenticationToken;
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
 * The OIDC sign-in of the Torg Codex adds the reader ownership of the DriveThruRPG key stored in the profile (ADR-064);
 * the roles of the profile never become ownership, and a failing key lets the sign-in succeed without ownership.
 */
class CodexOidcAuthoritiesMapperTest {
    private static final String KEY = "synthetic-drivethru-key";

    private final UserProfileQuery query = mock(UserProfileQuery.class);
    private final AuthenticationManager driveThru = mock(AuthenticationManager.class);

    private CodexOidcAuthoritiesMapper mapper(final Collection<GrantedAuthority> mapped) {
        GrantedAuthoritiesMapper profiles = authorities -> mapped;
        return new CodexOidcAuthoritiesMapper(profiles, query, driveThru);
    }

    private static List<GrantedAuthority> signedIn(final String... roles) {
        List<GrantedAuthority> authorities = new java.util.ArrayList<>(SignInFixtures.authorities(true, roles));
        authorities.add(SignInFixtures.oidcUserAuthority());
        return authorities;
    }

    private static UserProfile profile(final String key, final boolean locked) {
        UserProfile profile = UserProfile.newFor(SignInFixtures.PROFILE,
                new UserProfile.Identity(SignInFixtures.ISSUER, SignInFixtures.SUBJECT), "quinn", null, null,
                Set.of(), null, Clock.systemUTC());
        profile = key == null ? profile : profile.withDriveThruRpgApiKey(key, Clock.systemUTC());
        return locked ? profile.lock(Clock.systemUTC()) : profile;
    }

    @Test
    void storedKeyAddsTheOwnershipOfTheLibraryButNoRoleOfTheCatalogue() {
        when(query.findOwn(any())).thenReturn(Optional.of(profile(KEY, false)));
        when(driveThru.authenticate(any())).thenReturn(ApiKeyAuthenticationToken.authenticated(
                new DriveThruUserDetails(new DrivethruToken(), List.of("sourcebook-aysle", "ADMIN"))));

        var result = mapper(signedIn(CodexRoles.CHIEF_EDITOR)).mapAuthorities(List.of());

        assertThat(AuthorityUtils.authorityListToSet(result)).contains("ROLE_sourcebook-aysle", CodexRoles.CHIEF_EDITOR)
                .doesNotContain(CodexRoles.ADMIN);
        ArgumentCaptor<SecurityCaller> caller = ArgumentCaptor.forClass(SecurityCaller.class);
        verify(query).findOwn(caller.capture());
        assertThat(caller.getValue().profileId()).isEqualTo(SignInFixtures.PROFILE);
        assertThat(caller.getValue().subject()).isEqualTo(SignInFixtures.SUBJECT);
        assertThat(caller.getValue().issuer()).isEqualTo(SignInFixtures.ISSUER);
    }

    @Test
    void profileWithoutKeyOrLockedProfileOwnsNothing() {
        for (UserProfile profile : List.of(profile(null, false), profile(KEY, true), profile(" ", false))) {
            when(query.findOwn(any())).thenReturn(Optional.of(profile));

            var result = mapper(signedIn(CodexRoles.CHIEF_EDITOR)).mapAuthorities(List.of());

            assertThat(AuthorityUtils.authorityListToSet(result)).noneMatch(a -> a.equals("ROLE_sourcebook-aysle"));
        }
        verifyNoInteractions(driveThru);
    }

    @Test
    void rejectedKeyOrForeignPrincipalOwnsNothing() {
        when(query.findOwn(any())).thenReturn(Optional.of(profile(KEY, false)));
        when(driveThru.authenticate(any())).thenThrow(new BadCredentialsException("rejected"))
                .thenReturn(new TestingAuthenticationToken("foreign", null));

        assertThat(mapper(signedIn()).mapAuthorities(List.of())).hasSize(2);
        assertThat(mapper(signedIn()).mapAuthorities(List.of())).hasSize(2);
    }

    @Test
    void signInWithoutProfileOrWithoutIdTokenIsLeftAsMapped() {
        List<GrantedAuthority> withoutProfile = List.of(new SimpleGrantedAuthority(CodexRoles.CHIEF_EDITOR),
                SignInFixtures.oidcUserAuthority());
        List<GrantedAuthority> withoutIdToken = List.of(new UserProfileAuthority(SignInFixtures.PROFILE));

        assertThat(mapper(withoutProfile).mapAuthorities(List.of())).isSameAs(withoutProfile);
        assertThat(mapper(withoutIdToken).mapAuthorities(List.of())).isSameAs(withoutIdToken);
        verifyNoInteractions(query, driveThru);
    }
}
