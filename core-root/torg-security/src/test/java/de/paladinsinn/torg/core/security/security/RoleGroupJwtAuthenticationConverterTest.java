/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.MovingClock;
import de.paladinsinn.torg.core.security.application.port.in.LoginIdentity;
import de.paladinsinn.torg.core.security.application.port.in.SignedIn;
import de.paladinsinn.torg.core.security.application.port.in.UserNameTakenException;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.core.security.domain.RoleGroupMapping;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The bearer tokens of the REST APIs (ADR-007, ADR-056, ADR-064), adapted from the DCIS test
 * {@code KeycloakGroupJwtAuthenticationConverterTest}: the role groups of the token become the authorities of the role
 * catalogue, and the user profile of the token is resolved just in time. All identities are synthetic.
 */
class RoleGroupJwtAuthenticationConverterTest {
    private static final String ISSUER = "https://sso.example.test/realms/synthetic";
    private static final UUID PROFILE = UUID.fromString("90000000-0000-4000-8000-000000000001");

    private final UserProfileLogin login = mock(UserProfileLogin.class);
    private final RoleGroupJwtAuthenticationConverter converter = converter("groups", null, null);
    private final RoleGroupJwtAuthenticationConverter withProfiles = converter("groups", null,
            new BearerTokenProfileResolver(login, new MovingClock()));

    private static RoleGroupJwtAuthenticationConverter converter(final String groupClaim, final String parent,
                                                                 final BearerTokenProfileResolver profiles) {
        return new RoleGroupJwtAuthenticationConverter(
                new RoleGroupAuthorities(new RoleGroupMapping(Fixtures.catalogue(), parent), groupClaim), profiles);
    }

    private static Jwt.Builder jwt() {
        return Jwt.withTokenValue("token").header("alg", "none").subject("subject-id");
    }

    @Test
    void roleGroupsBecomeRolesAndThePreferredUsernameTheName() {
        AbstractAuthenticationToken token = converter.convert(jwt()
                .claim("preferred_username", "tester42")
                .claim("groups", List.of("/chief-editor", "/editors/SYN-A", "/codex/admin", "/player"))
                .build());

        assertThat(token.getName()).isEqualTo("tester42");
        assertThat(token.getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .as("a group that is no role group grants no role")
                .containsExactlyInAnyOrder("ROLE_CHIEF_EDITOR", "ROLE_EDITOR_SYN-A");
    }

    @Test
    void roleGroupsOutsideTheirExactPathGrantNoRole() {
        AbstractAuthenticationToken token = converter.convert(jwt()
                .claim("groups", List.of("/team/admin", "/Admin", "admin", "/editors", "/editors/a/b", "/admin "))
                .build());

        assertThat(token.getAuthorities()).isEmpty();
    }

    @Test
    void aConfiguredParentIsTheOnlyPlaceOfTheRoleGroups() {
        RoleGroupJwtAuthenticationConverter nested = converter("groups", "syn-codex", null);

        assertThat(nested.convert(jwt().claim("groups", List.of("/syn-codex/admin", "/chief-editor")).build())
                .getAuthorities()).extracting(GrantedAuthority::getAuthority).containsExactly("ROLE_ADMIN");
    }

    @Test
    void theSubjectIsTheFallbackNameAndNoGroupsMeansNoRoles() {
        assertThat(converter.convert(jwt().build()).getName()).isEqualTo("subject-id");
        assertThat(converter.convert(jwt().claim("preferred_username", " ").build()).getName())
                .isEqualTo("subject-id");
        assertThat(converter.convert(jwt().claim("groups", 42).build()).getAuthorities()).isEmpty();
    }

    @Test
    void theGroupClaimIsConfigurableAndRequired() {
        AbstractAuthenticationToken token = converter("codex-groups", null, null)
                .convert(jwt().claim("codex-groups", "/admin").claim("groups", List.of("/chief-editor")).build());

        assertThat(token.getAuthorities()).extracting(GrantedAuthority::getAuthority).containsExactly("ROLE_ADMIN");
        assertThatNullPointerException().isThrownBy(() -> converter(null, null, null));
        assertThatNullPointerException().isThrownBy(() -> new RoleGroupJwtAuthenticationConverter(null, null));
        assertThatNullPointerException().isThrownBy(() -> new RoleGroupAuthorities(null, "groups"));
    }

    // ---- the user profile of the token, just in time (ADR-056) ----

    @Test
    void theProfileOfTheTokenIsResolvedAndAddedAsAuthority() {
        when(login.signInWithBearerToken(any())).thenReturn(new SignedIn(PROFILE, Set.of(Fixtures.ADMIN,
                Fixtures.CHIEF), true));

        AbstractAuthenticationToken token = withProfiles.convert(jwt().issuer(ISSUER)
                .claim("preferred_username", "test-editor-a").claim("name", "Test Editor A")
                .claim("email", "a@example.invalid").claim("groups", List.of("/chief-editor")).build());

        assertThat(token.getName()).isEqualTo("test-editor-a");
        assertThat(token.getAuthorities()).containsExactlyInAnyOrder(
                new SimpleGrantedAuthority("ROLE_CHIEF_EDITOR"), new UserProfileAuthority(PROFILE));
        // The identity carries the roles of the token only; the profile adds none, even if it has more (ADR-056).
        verify(login).signInWithBearerToken(new LoginIdentity(ISSUER, "subject-id", "test-editor-a",
                "Test Editor A", "a@example.invalid", Set.of(Fixtures.CHIEF), null));
        verify(login, never()).signIn(any());
    }

    @Test
    void aRoleThatTheProfileLostAfterTheIssueOfTheTokenDoesNotCount() {
        Instant issuedAt = Instant.parse("2026-12-24T09:59:00Z");
        when(login.signInWithBearerToken(any())).thenReturn(new SignedIn(PROFILE, Set.of(Fixtures.EDITOR_A), true));

        AbstractAuthenticationToken token = withProfiles.convert(jwt().issuer(ISSUER).issuedAt(issuedAt)
                .claim("groups", List.of("/admin", "/editors/SYN-A", "/editors/SYN-B")).build());

        assertThat(token.getAuthorities()).containsExactlyInAnyOrder(
                new SimpleGrantedAuthority("ROLE_EDITOR_SYN-A"), new UserProfileAuthority(PROFILE));
        verify(login).signInWithBearerToken(new LoginIdentity(ISSUER, "subject-id", "subject-id", null, null,
                Set.of(Fixtures.ADMIN, Fixtures.EDITOR_A, Fixtures.EDITOR_B), null, issuedAt));
    }

    @Test
    void anInactiveProfileGetsNoRole() {
        when(login.signInWithBearerToken(any())).thenReturn(new SignedIn(PROFILE, Set.of(Fixtures.ADMIN), false));

        AbstractAuthenticationToken token = withProfiles.convert(jwt().issuer(ISSUER)
                .claim("groups", List.of("/admin")).build());

        assertThat(token.getAuthorities()).containsExactly(new UserProfileAuthority(PROFILE, false));
    }

    @Test
    void theSubjectIsTheUserNameOfTheIdentityWithoutPreferredUsername() {
        when(login.signInWithBearerToken(any())).thenReturn(new SignedIn(PROFILE, Set.of(), true));

        AbstractAuthenticationToken token = withProfiles.convert(jwt().issuer(ISSUER).build());

        assertThat(token.getAuthorities()).containsExactly(new UserProfileAuthority(PROFILE));
        verify(login).signInWithBearerToken(new LoginIdentity(ISSUER, "subject-id", "subject-id", null, null,
                Set.of(), null));
    }

    @Test
    void aTokenWithoutIssuerOrSubjectHasNoProfile() {
        assertThat(withProfiles.convert(jwt().claim("groups", List.of("/admin")).build()).getAuthorities())
                .containsExactly(new SimpleGrantedAuthority("ROLE_ADMIN"));
        assertThat(withProfiles.convert(jwt().claim("iss", " ").build()).getAuthorities()).isEmpty();
        assertThat(withProfiles.convert(Jwt.withTokenValue("token").header("alg", "none").issuer(ISSUER)
                .subject(" ").claim("preferred_username", "nobody").build()).getAuthorities()).isEmpty();
        Jwt withoutSubject = Jwt.withTokenValue("token").header("alg", "none").issuer(ISSUER)
                .claim("preferred_username", "nobody").build();
        assertThat(withProfiles.convert(withoutSubject).getAuthorities()).isEmpty();

        verifyNoInteractions(login);
    }

    @Test
    void aConverterWithoutResolverAddsNoProfile() {
        assertThat(converter.convert(jwt().issuer(ISSUER).claim("groups", List.of("/admin")).build())
                .getAuthorities()).containsExactly(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    @Test
    void aProfileThatIsNotAvailableRefusesTheRequest() {
        when(login.signInWithBearerToken(any())).thenThrow(new IllegalStateException("synthetic failure"));

        Jwt jwt = jwt().issuer(ISSUER).claim("groups", List.of("/admin")).build();

        assertThatThrownBy(() -> withProfiles.convert(jwt)).isInstanceOf(ProfileUnavailableException.class);
    }

    @Test
    void aUserNameOfAnotherIdentityIsRefused() {
        when(login.signInWithBearerToken(any())).thenThrow(new UserNameTakenException());
        Jwt jwt = jwt().issuer(ISSUER).claim("preferred_username", "test-editor-a").build();

        assertThatThrownBy(() -> withProfiles.convert(jwt))
                .isInstanceOfSatisfying(OAuth2AuthenticationException.class, refused -> assertThat(
                        refused.getError().getErrorCode())
                        .isEqualTo(UserProfileLoginAuthoritiesMapper.USER_NAME_TAKEN));
    }
}
