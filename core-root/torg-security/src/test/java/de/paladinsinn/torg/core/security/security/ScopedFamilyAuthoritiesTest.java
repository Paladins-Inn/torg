/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import de.paladinsinn.torg.core.security.application.port.in.SignedIn;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.RoleCatalogue;
import de.paladinsinn.torg.core.security.domain.RoleGroupMapping;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.when;

/**
 * The authorities of a fixed role and a scoped family of the same name with a closed list of scopes (ADR-064): the
 * login maps the exact group paths to {@code ROLE_EDITOR} and {@code ROLE_EDITOR_<scope>}, a locked profile signs in
 * without either, and the check of the profile state revokes both from the session of a profile locked later. The
 * profiles and scopes are synthetic.
 */
@ExtendWith(MockitoExtension.class)
class ScopedFamilyAuthoritiesTest {
    private static final String ISSUER = "https://sso.example.invalid/realms/syn";
    private static final UUID PROFILE = UUID.fromString("00000000-0000-4000-8000-0000000000e1");
    private static final Instant NOW = Instant.parse("2026-12-27T12:00:00Z");
    private static final RoleCatalogue CATALOGUE = new RoleCatalogue(List.of("editor"),
            Map.of("editor", "ROLE_EDITOR_"), Map.of("editor", List.of("syn-faction", "delphi-council")));
    private static final RoleGroupAuthorities GROUPS =
            new RoleGroupAuthorities(new RoleGroupMapping(CATALOGUE, "syn"), "groups");

    @Mock
    private UserProfileLogin login;
    @Mock
    private UserProfileQuery query;

    private static Set<String> names(final Collection<? extends GrantedAuthority> authorities) {
        return authorities.stream().map(GrantedAuthority::getAuthority).collect(Collectors.toCollection(TreeSet::new));
    }

    private static OidcUserAuthority user() {
        OidcIdToken token = new OidcIdToken("token", NOW, NOW.plusSeconds(600), Map.of("iss", ISSUER, "sub", "sub-syn",
                "groups", List.of("/syn/editor", "/syn/editor/syn-faction", "/syn/editor/unknown",
                        "/syn/editor/Syn-faction", "/syn/editor/syn-faction/deeper")));
        return new OidcUserAuthority(token);
    }

    private UserProfileLoginAuthoritiesMapper mapper() {
        return new UserProfileLoginAuthoritiesMapper(GROUPS, login, "preferred_username", Optional::empty);
    }

    @Test
    void theLoginMapsTheExactGroupsOfTheFixedRoleAndTheFamily() {
        when(login.signIn(argThat(identity -> identity.roles().equals(Set.of("editor", "editor/syn-faction")))))
                .thenReturn(new SignedIn(PROFILE, Set.of("editor", "editor/syn-faction"), true));

        assertThat(names(mapper().mapAuthorities(List.of(user())))).containsExactly("OIDC_USER", "ROLE_EDITOR",
                "ROLE_EDITOR_syn-faction", UserProfileAuthority.AUTHORITY);
    }

    @Test
    void aLockedProfileSignsInWithoutTheFixedRoleAndTheFamily() {
        when(login.signIn(any())).thenReturn(new SignedIn(PROFILE, Set.of("editor", "editor/syn-faction"), false));

        assertThat(names(mapper().mapAuthorities(List.of(user()))))
                .containsExactly("OIDC_USER", UserProfileAuthority.AUTHORITY);
    }

    @Test
    void theCheckOfTheProfileStateRevokesTheFixedRoleAndTheFamily() {
        List<GrantedAuthority> authorities = List.of(new SimpleGrantedAuthority("OIDC_USER"),
                new SimpleGrantedAuthority("ROLE_EDITOR"), new SimpleGrantedAuthority("ROLE_EDITOR_syn-faction"),
                new SimpleGrantedAuthority("ROLE_EDITOR_delphi-council"), new UserProfileAuthority(PROFILE, true));
        OidcIdToken token = new OidcIdToken("id", NOW, NOW.plusSeconds(60), Map.of("iss", ISSUER, "sub", "syn"));
        OAuth2AuthenticationToken session = new OAuth2AuthenticationToken(new DefaultOidcUser(authorities, token),
                authorities, "sso");
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        when(query.findOwn(any())).thenReturn(Optional.of(UserProfile.builder().id(PROFILE).version(1L).created(NOW)
                .modified(NOW).issuer(ISSUER).subject("syn").userName("syn").name("Syn").timeZone("UTC")
                .roles(Set.of("editor", "editor/syn-faction")).build().lock(clock)));
        ProfileSessionState state = new ProfileSessionState(query, new SecurityCallerFactory(CATALOGUE), CATALOGUE,
                Duration.ofMinutes(1), clock);

        Authentication current = state.current(session);

        assertThat(List.<GrantedAuthority>copyOf(current.getAuthorities())).containsExactlyInAnyOrder(
                new SimpleGrantedAuthority("OIDC_USER"), new UserProfileAuthority(PROFILE, false));
    }
}
