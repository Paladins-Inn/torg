/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import de.paladinsinn.torg.dcis.application.port.in.LoginIdentity;
import de.paladinsinn.torg.dcis.application.port.in.SignedIn;
import de.paladinsinn.torg.dcis.application.port.in.UserNameTakenException;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.security.BearerTokenProfileResolver;
import de.paladinsinn.torg.dcis.security.KeycloakGroupAuthoritiesMapper;
import de.paladinsinn.torg.dcis.security.UserProfileAuthority;
import de.paladinsinn.torg.dcis.security.UserProfileSyncAuthoritiesMapper;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class KeycloakGroupJwtAuthenticationConverterTest {
    private final KeycloakGroupJwtAuthenticationConverter converter =
            converter("groups", null, null);

    private static KeycloakGroupJwtAuthenticationConverter converter(
            final String groupClaim, final String roleGroupParent, final BearerTokenProfileResolver profiles) {
        return new KeycloakGroupJwtAuthenticationConverter(
                new KeycloakGroupAuthoritiesMapper(groupClaim, roleGroupParent), profiles);
    }

    private static Jwt.Builder jwt() {
        return Jwt.withTokenValue("token").header("alg", "none").subject("subject-id");
    }

    @Test
    void roleGroupsBecomeRolesAndThePreferredUsernameTheName() {
        AbstractAuthenticationToken token = converter.convert(jwt()
                .claim("preferred_username", "tester42")
                .claim("groups", List.of("/orga", "/dcis/player"))
                .build());

        assertThat(token.getName()).isEqualTo("tester42");
        assertThat(token.getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .as("a group that is no role group grants no role").containsExactly("ROLE_ORGA");
    }

    @Test
    void roleGroupsOutsideTheirExactPathGrantNoRole() {
        AbstractAuthenticationToken token = converter.convert(jwt()
                .claim("groups", List.of("/dcis/orga", "/team/admin", "/x/judge", "/a/b/commander", "/c/handler"))
                .build());

        assertThat(token.getAuthorities()).isEmpty();
    }

    @Test
    void aConfiguredParentIsTheOnlyPlaceOfTheRoleGroups() {
        KeycloakGroupJwtAuthenticationConverter nested = converter("groups", "dcis", null);

        assertThat(nested.convert(jwt().claim("groups", List.of("/dcis/orga", "/admin", "/other/judge")).build())
                .getAuthorities()).extracting(GrantedAuthority::getAuthority).containsExactly("ROLE_ORGA");
    }

    @Test
    void theSubjectIsTheFallbackNameAndNoGroupsMeansNoRoles() {
        assertThat(converter.convert(jwt().build()).getName()).isEqualTo("subject-id");
        assertThat(converter.convert(jwt().claim("preferred_username", " ").build()).getName())
                .isEqualTo("subject-id");
        assertThat(converter.convert(jwt().build()).getAuthorities()).isEmpty();
    }

    @Test
    void theGroupClaimIsConfigurable() {
        AbstractAuthenticationToken token = converter("dcis-groups", null, null)
                .convert(jwt().claim("dcis-groups", "/admin").claim("groups", List.of("player")).build());

        assertThat(token.getAuthorities()).extracting(GrantedAuthority::getAuthority).containsExactly("ROLE_ADMIN");
        assertThat(converter("dcis-groups", null, null)
                .convert(jwt().claim("dcis-groups", "admin").build()).getAuthorities())
                .as("a role group without path grants no role").isEmpty();
    }

    @Test
    void theGroupClaimIsRequired() {
        assertThatThrownBy(() -> converter(null, null, null))
                .isInstanceOf(NullPointerException.class);
    }

    // ---- the user profile of the token, just in time (ADR-056) ----

    private static final String ISSUER = "https://sso.example.test/realms/synthetic";
    private static final UUID PROFILE = UUID.fromString("90000000-0000-4000-8000-000000000001");

    private final UserProfileLogin login = mock(UserProfileLogin.class);
    private final KeycloakGroupJwtAuthenticationConverter withProfiles = converter(
            "groups", null, new BearerTokenProfileResolver(login));

    @Test
    void theProfileOfTheTokenIsResolvedAndAddedAsAuthority() {
        when(login.signInWithBearerToken(any())).thenReturn(new SignedIn(PROFILE, Set.of(UserRole.HANDLER,
                UserRole.ADMIN)));

        AbstractAuthenticationToken token = withProfiles.convert(jwt().issuer(ISSUER)
                .claim("preferred_username", "test-player-a").claim("name", "Test Player A")
                .claim("email", "a@example.invalid").claim("groups", List.of("/commander")).build());

        assertThat(token.getName()).isEqualTo("test-player-a");
        assertThat(token.getAuthorities()).containsExactlyInAnyOrder(new SimpleGrantedAuthority("ROLE_COMMANDER"),
                new UserProfileAuthority(PROFILE));
        // The identity carries the roles of the token only; the profile adds none, even if it has more (ADR-056).
        verify(login).signInWithBearerToken(new LoginIdentity(ISSUER, "subject-id", "test-player-a",
                "Test Player A", "a@example.invalid", Set.of("COMMANDER")));
        // The REST API never takes the path of the web login, which may write the base role to Keycloak.
        verify(login, never()).signIn(any());
    }

    @Test
    void theSubjectIsTheUserNameOfTheIdentityWithoutPreferredUsername() {
        when(login.signInWithBearerToken(any())).thenReturn(new SignedIn(PROFILE, Set.of()));

        AbstractAuthenticationToken token = withProfiles.convert(jwt().issuer(ISSUER).build());

        assertThat(token.getAuthorities()).containsExactly(new UserProfileAuthority(PROFILE));
        verify(login).signInWithBearerToken(new LoginIdentity(ISSUER, "subject-id", "subject-id", null, null,
                Set.of()));
    }

    @Test
    void aTokenWithoutIssuerOrSubjectHasNoProfile() {
        assertThat(withProfiles.convert(jwt().claim("groups", List.of("/orga")).build()).getAuthorities())
                .containsExactly(new SimpleGrantedAuthority("ROLE_ORGA"));
        assertThat(withProfiles.convert(jwt().claim("iss", " ").build()).getAuthorities()).isEmpty();
        assertThat(withProfiles.convert(Jwt.withTokenValue("token").header("alg", "none").issuer(ISSUER)
                .claim("preferred_username", "nobody").build()).getAuthorities()).isEmpty();
        assertThat(withProfiles.convert(Jwt.withTokenValue("token").header("alg", "none").issuer(ISSUER)
                .subject(" ").claim("preferred_username", "nobody").build()).getAuthorities()).isEmpty();

        verifyNoInteractions(login);
    }

    @Test
    void aConverterWithoutResolverAddsNoProfile() {
        assertThat(converter.convert(jwt().issuer(ISSUER).claim("groups", List.of("/judge")).build())
                .getAuthorities()).containsExactly(new SimpleGrantedAuthority("ROLE_JUDGE"));
    }

    @Test
    void aProfileThatCannotBeStoredLeavesTheRequestWithoutProfile() {
        when(login.signInWithBearerToken(any())).thenThrow(new IllegalStateException("synthetic failure"));

        AbstractAuthenticationToken token = withProfiles.convert(jwt().issuer(ISSUER)
                .claim("groups", List.of("/handler")).build());

        assertThat(token.getAuthorities()).containsExactly(new SimpleGrantedAuthority("ROLE_HANDLER"));
    }

    @Test
    void aUserNameOfAnotherIdentityIsRefused() {
        when(login.signInWithBearerToken(any())).thenThrow(new UserNameTakenException());

        assertThatThrownBy(() -> withProfiles.convert(jwt().issuer(ISSUER)
                .claim("preferred_username", "test-player-a").build()))
                .isInstanceOfSatisfying(OAuth2AuthenticationException.class, refused -> assertThat(
                        refused.getError().getErrorCode()).isEqualTo(UserProfileSyncAuthoritiesMapper.USER_NAME_TAKEN));
    }
}
