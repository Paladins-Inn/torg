/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.application.port.in.LoginIdentity;
import de.paladinsinn.torg.core.security.application.port.in.SignedIn;
import de.paladinsinn.torg.core.security.application.port.in.UserNameTakenException;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.core.security.domain.RoleGroupMapping;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.OidcUserInfo;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;
import org.springframework.security.oauth2.core.user.OAuth2UserAuthority;

import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The session start of an OpenID Connect login (ADR-056, ADR-064), adapted from the DCIS tests
 * {@code UserProfileSyncAuthoritiesMapperTest} and {@code UserProfileSyncTimeZoneTest}: the profile is synchronized with
 * the roles of the token, the roles of the profile flow into the authorities of the session, and the time zone of the
 * browser goes with the login. All identities are synthetic.
 */
@ExtendWith(MockitoExtension.class)
class UserProfileLoginAuthoritiesMapperTest {
    private static final UUID PROFILE = UUID.fromString("00000000-0000-4000-8000-0000000000c1");
    private static final String ISSUER = "https://sso.example.invalid/realms/syn";
    private static final RoleGroupAuthorities GROUPS =
            new RoleGroupAuthorities(new RoleGroupMapping(Fixtures.catalogue(), "syn-codex"), "groups");

    @Mock
    private UserProfileLogin login;

    private UserProfileLoginAuthoritiesMapper mapper() {
        return mapper(Optional::empty);
    }

    private UserProfileLoginAuthoritiesMapper mapper(final LoginTimeZoneSource zone) {
        return new UserProfileLoginAuthoritiesMapper(GROUPS, login, "preferred_username", zone);
    }

    private static OidcIdToken token(final Map<String, Object> extra) {
        Map<String, Object> claims = new HashMap<>(Map.of("iss", ISSUER, "sub", "sub-syn"));
        claims.putAll(extra);
        return new OidcIdToken("token", Instant.parse("2026-12-21T10:00:00Z"), Instant.parse("2026-12-21T11:00:00Z"),
                claims);
    }

    private static Set<String> names(final Collection<? extends GrantedAuthority> authorities) {
        Set<String> result = new HashSet<>();
        authorities.forEach(authority -> result.add(authority.getAuthority()));
        return result;
    }

    private LoginIdentity signedIn() {
        ArgumentCaptor<LoginIdentity> identity = ArgumentCaptor.forClass(LoginIdentity.class);
        verify(login).signIn(identity.capture());
        return identity.getValue();
    }

    @Test
    void theCollaboratorsAreRequired() {
        LoginTimeZoneSource zone = Optional::empty;

        assertThatNullPointerException().isThrownBy(() -> new UserProfileLoginAuthoritiesMapper(null, login, "u",
                zone));
        assertThatNullPointerException().isThrownBy(() -> new UserProfileLoginAuthoritiesMapper(GROUPS, null, "u",
                zone));
        assertThatNullPointerException().isThrownBy(() -> new UserProfileLoginAuthoritiesMapper(GROUPS, login, null,
                zone));
        assertThatNullPointerException().isThrownBy(() -> new UserProfileLoginAuthoritiesMapper(GROUPS, login, "u",
                null));
    }

    @Test
    void theLoginSynchronizesTheProfileAndAddsTheRolesOfTheProfile() {
        when(login.signIn(any())).thenReturn(new SignedIn(PROFILE, Set.of(Fixtures.CHIEF, Fixtures.EDITOR_A), true));
        OidcUserAuthority authority = new OidcUserAuthority(token(Map.of("preferred_username", "syn-user",
                "name", "SYN User", "email", "syn@example.invalid",
                "groups", List.of("/syn-codex/chief-editor", "/syn-codex/editors/SYN-A", "chief-editor"))));

        Collection<? extends GrantedAuthority> result = mapper().mapAuthorities(List.of(authority,
                new SimpleGrantedAuthority("SCOPE_openid")));

        assertThat(names(result)).containsExactlyInAnyOrder("OIDC_USER", "SCOPE_openid", "ROLE_CHIEF_EDITOR",
                "ROLE_EDITOR_SYN-A", UserProfileAuthority.AUTHORITY);
        assertThat(result).filteredOn(UserProfileAuthority.class::isInstance).singleElement()
                .isEqualTo(new UserProfileAuthority(PROFILE));
        LoginIdentity identity = signedIn();
        assertThat(identity.issuer()).isEqualTo(ISSUER);
        assertThat(identity.subject()).isEqualTo("sub-syn");
        assertThat(identity.userName()).isEqualTo("syn-user");
        assertThat(identity.name()).isEqualTo("SYN User");
        assertThat(identity.email()).isEqualTo("syn@example.invalid");
        assertThat(identity.timeZone()).isNull();
        assertThat(identity.roles()).as("a group name without path grants no role")
                .containsExactlyInAnyOrder(Fixtures.CHIEF, Fixtures.EDITOR_A);
    }

    @Test
    void anInactiveProfileSignsInWithoutRoles() {
        when(login.signIn(any())).thenReturn(new SignedIn(PROFILE, Set.of(Fixtures.ADMIN), false));
        OidcUserAuthority authority = new OidcUserAuthority(token(Map.of("groups", List.of("/syn-codex/admin"))));

        Collection<? extends GrantedAuthority> result = mapper().mapAuthorities(List.of(authority));

        assertThat(names(result)).containsExactlyInAnyOrder("OIDC_USER", UserProfileAuthority.AUTHORITY);
    }

    @Test
    void theProfileAuthorityCarriesWhetherTheProfileIsActive() {
        OidcUserAuthority authority = new OidcUserAuthority(token(Map.of("groups", List.of("/syn-codex/admin"))));
        when(login.signIn(any())).thenReturn(new SignedIn(PROFILE, Set.of(Fixtures.ADMIN), false));

        assertThat(mapper().mapAuthorities(List.of(authority))).filteredOn(UserProfileAuthority.class::isInstance)
                .singleElement().isEqualTo(new UserProfileAuthority(PROFILE, false));

        when(login.signIn(any())).thenReturn(new SignedIn(PROFILE, Set.of(Fixtures.ADMIN), true));
        assertThat(mapper().mapAuthorities(List.of(authority))).filteredOn(UserProfileAuthority.class::isInstance)
                .singleElement().isEqualTo(new UserProfileAuthority(PROFILE, true));
        assertThat(new UserProfileAuthority(PROFILE).active()).as("the authority of an active profile").isTrue();
    }

    @Test
    void missingClaimsComeFromTheUserInfo() {
        when(login.signIn(any())).thenReturn(new SignedIn(PROFILE, Set.of(), true));
        OidcUserInfo info = new OidcUserInfo(Map.of("sub", "sub-syn", "preferred_username", "syn-info",
                "name", "Info Name"));

        mapper().mapAuthorities(List.of(new OidcUserAuthority(token(Map.of()), info)));

        LoginIdentity identity = signedIn();
        assertThat(identity.userName()).isEqualTo("syn-info");
        assertThat(identity.name()).isEqualTo("Info Name");
        assertThat(identity.email()).isNull();
    }

    @Test
    void withoutAUserNameTheSubjectNamesTheUser() {
        when(login.signIn(any())).thenReturn(new SignedIn(PROFILE, Set.of(), true));

        mapper().mapAuthorities(List.of(new OidcUserAuthority(token(Map.of()))));
        assertThat(signedIn().userName()).isEqualTo("sub-syn");
    }

    @Test
    void aBlankUserNameIsReplacedByTheSubject() {
        when(login.signIn(any())).thenReturn(new SignedIn(PROFILE, Set.of(), true));

        mapper().mapAuthorities(List.of(new OidcUserAuthority(token(Map.of("preferred_username", " ")))));
        assertThat(signedIn().userName()).isEqualTo("sub-syn");
    }

    @Test
    void theZoneOfTheBrowserGoesWithTheLogin() {
        when(login.signIn(any())).thenReturn(new SignedIn(PROFILE, Set.of(), true));

        mapper(() -> Optional.of("Europe/Berlin")).mapAuthorities(List.of(new OidcUserAuthority(token(Map.of()))));

        assertThat(signedIn().timeZone()).isEqualTo("Europe/Berlin");
    }

    @Test
    void aFailedSynchronizationKeepsTheLoginWithTheTokenRolesOnly() {
        when(login.signIn(any())).thenThrow(new IllegalStateException("database down"));
        OidcUserAuthority authority = new OidcUserAuthority(token(Map.of("preferred_username", "syn-user",
                "groups", List.of("/syn-codex/admin"))));

        Collection<? extends GrantedAuthority> result = mapper().mapAuthorities(List.of(authority));

        assertThat(names(result)).containsExactlyInAnyOrder("OIDC_USER", "ROLE_ADMIN");
        assertThat(result).as("a session without profile owns nothing")
                .noneMatch(UserProfileAuthority.class::isInstance);
    }

    @Test
    void aUserNameOfAnotherIdentityRefusesTheLogin() {
        when(login.signIn(any())).thenThrow(new UserNameTakenException());
        List<GrantedAuthority> authorities = List.of(new OidcUserAuthority(token(Map.of("preferred_username",
                "syn-user"))));
        UserProfileLoginAuthoritiesMapper mapper = mapper();

        assertThatThrownBy(() -> mapper.mapAuthorities(authorities))
                .isInstanceOfSatisfying(OAuth2AuthenticationException.class, refused -> {
                    assertThat(refused.getError().getErrorCode())
                            .isEqualTo(UserProfileLoginAuthoritiesMapper.USER_NAME_TAKEN);
                    assertThat(refused.getError().getDescription()).doesNotContain("syn-user");
                });
    }

    @Test
    void aLoginWithoutOpenIdConnectSynchronizesNothing() {
        OAuth2UserAuthority authority = new OAuth2UserAuthority(Map.of("sub", "syn",
                "groups", List.of("/syn-codex/chief-editor")));

        assertThat(names(mapper().mapAuthorities(List.of(authority))))
                .containsExactlyInAnyOrder("OAUTH2_USER", "ROLE_CHIEF_EDITOR");
        verifyNoInteractions(login);
    }
}
