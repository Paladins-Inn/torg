/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.security;

import de.paladinsinn.torg.dcis.application.port.in.LoginIdentity;
import de.paladinsinn.torg.dcis.application.port.in.SignedIn;
import de.paladinsinn.torg.dcis.application.port.in.UserNameTakenException;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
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
import java.util.List;
import java.util.Map;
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
 * The session start of an OpenID Connect login (ADR-056): the profile is synchronized with the roles of the token, and
 * the synchronized roles flow into the authorities of the session. All identities are synthetic.
 */
@ExtendWith(MockitoExtension.class)
class UserProfileSyncAuthoritiesMapperTest {
    private static final UUID PROFILE = UUID.fromString("00000000-0000-4000-8000-0000000000c1");
    private static final String ISSUER = "https://sso.example.invalid/realms/syn";

    @Mock
    private UserProfileLogin login;

    private UserProfileSyncAuthoritiesMapper mapper() {
        return new UserProfileSyncAuthoritiesMapper(new KeycloakGroupAuthoritiesMapper(), login, "preferred_username");
    }

    private static OidcIdToken token(final Map<String, Object> extra) {
        Map<String, Object> claims = new HashMap<>(Map.of("iss", ISSUER, "sub", "sub-syn"));
        claims.putAll(extra);
        return new OidcIdToken("token", Instant.parse("2026-12-21T10:00:00Z"), Instant.parse("2026-12-21T11:00:00Z"),
                claims);
    }

    private static Set<String> names(final Collection<? extends GrantedAuthority> authorities) {
        Set<String> result = new java.util.HashSet<>();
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
        KeycloakGroupAuthoritiesMapper groups = new KeycloakGroupAuthoritiesMapper();

        assertThatNullPointerException().isThrownBy(() -> new UserProfileSyncAuthoritiesMapper(null, login, "u"));
        assertThatNullPointerException().isThrownBy(() -> new UserProfileSyncAuthoritiesMapper(groups, null, "u"));
        assertThatNullPointerException().isThrownBy(() -> new UserProfileSyncAuthoritiesMapper(groups, login, null));
    }

    @Test
    void theLoginSynchronizesTheProfileAndAddsTheSynchronizedRoles() {
        when(login.signIn(any())).thenReturn(new SignedIn(PROFILE, Set.of(UserRole.HANDLER, UserRole.COMMANDER)));
        OidcUserAuthority authority = new OidcUserAuthority(token(Map.of("preferred_username", "syn-user",
                "name", "SYN User", "email", "syn@example.invalid", "groups", List.of("/commander", "player"))));

        Collection<? extends GrantedAuthority> result = mapper().mapAuthorities(List.of(authority,
                new SimpleGrantedAuthority("SCOPE_openid")));

        assertThat(names(result)).containsExactlyInAnyOrder("OIDC_USER", "SCOPE_openid", "ROLE_COMMANDER",
                "ROLE_PLAYER", "ROLE_HANDLER", UserProfileAuthority.AUTHORITY);
        assertThat(result).filteredOn(UserProfileAuthority.class::isInstance).singleElement()
                .isEqualTo(new UserProfileAuthority(PROFILE));
        LoginIdentity identity = signedIn();
        assertThat(identity.issuer()).isEqualTo(ISSUER);
        assertThat(identity.subject()).isEqualTo("sub-syn");
        assertThat(identity.userName()).isEqualTo("syn-user");
        assertThat(identity.name()).isEqualTo("SYN User");
        assertThat(identity.email()).isEqualTo("syn@example.invalid");
        assertThat(identity.roles()).containsExactlyInAnyOrder("COMMANDER", "PLAYER");
    }

    @Test
    void missingClaimsComeFromTheUserInfo() {
        when(login.signIn(any())).thenReturn(new SignedIn(PROFILE, Set.of(UserRole.HANDLER)));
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
        when(login.signIn(any())).thenReturn(new SignedIn(PROFILE, Set.of(UserRole.HANDLER)));

        mapper().mapAuthorities(List.of(new OidcUserAuthority(token(Map.of()))));
        assertThat(signedIn().userName()).isEqualTo("sub-syn");
    }

    @Test
    void aBlankUserNameIsReplacedByTheSubject() {
        when(login.signIn(any())).thenReturn(new SignedIn(PROFILE, Set.of(UserRole.HANDLER)));

        mapper().mapAuthorities(List.of(new OidcUserAuthority(token(Map.of("preferred_username", " ")))));
        assertThat(signedIn().userName()).isEqualTo("sub-syn");
    }

    @Test
    void aFailedSynchronizationKeepsTheLoginWithTheTokenRolesAndTheBaseRole() {
        when(login.signIn(any())).thenThrow(new IllegalStateException("database down"));
        OidcUserAuthority authority = new OidcUserAuthority(token(Map.of("preferred_username", "syn-user",
                "groups", List.of("orga"))));

        Collection<? extends GrantedAuthority> result = mapper().mapAuthorities(List.of(authority));

        assertThat(names(result)).containsExactlyInAnyOrder("OIDC_USER", "ROLE_ORGA", "ROLE_HANDLER");
        assertThat(result).as("a session without profile owns nothing").noneMatch(UserProfileAuthority.class::isInstance);
    }

    @Test
    void aUserNameOfAnotherIdentityRefusesTheLogin() {
        when(login.signIn(any())).thenThrow(new UserNameTakenException());
        OidcUserAuthority authority = new OidcUserAuthority(token(Map.of("preferred_username", "syn-user")));
        List<GrantedAuthority> authorities = List.of(authority);
        UserProfileSyncAuthoritiesMapper mapper = mapper();

        assertThatThrownBy(() -> mapper.mapAuthorities(authorities))
                .isInstanceOfSatisfying(OAuth2AuthenticationException.class, refused ->
                        assertThat(refused.getError().getErrorCode())
                                .isEqualTo(UserProfileSyncAuthoritiesMapper.USER_NAME_TAKEN));
    }

    @Test
    void aLoginWithoutOpenIdConnectSynchronizesNothing() {
        OAuth2UserAuthority authority = new OAuth2UserAuthority(Map.of("sub", "syn", "groups", List.of("judge")));

        assertThat(names(mapper().mapAuthorities(List.of(authority))))
                .containsExactlyInAnyOrder("OAUTH2_USER", "ROLE_JUDGE");
        verifyNoInteractions(login);
    }
}
