/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.security;

import de.paladinsinn.torg.cen.domain.EditorCaller;
import de.paladinsinn.torg.cen.domain.FactionCatalogue;
import de.paladinsinn.torg.core.security.application.port.in.SignedIn;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.core.security.domain.RoleCatalogue;
import de.paladinsinn.torg.core.security.domain.RoleGroupMapping;
import de.paladinsinn.torg.core.security.security.RoleGroupAuthorities;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import de.paladinsinn.torg.core.security.security.UserProfileLoginAuthoritiesMapper;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;
import org.springframework.security.oauth2.core.user.OAuth2UserAuthority;

import java.time.Instant;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The closed list of the editor groups (ADR-056, ADR-064, ADR-065): the role catalogue of CEN in {@code torg-security}
 * with the fixed role {@code editor} and the scoped family {@code editor} whose closed list of scopes is the faction
 * catalogue ({@link CenSecurityConfig#cenEditorScopes(FactionCatalogue)}): exact paths only, factions of the catalogue
 * only, no faction role for a locked profile, and the translation of the authorities into the editor of the use cases.
 */
class EditorRolesTest {
    private static final FactionCatalogue FACTIONS = new FactionCatalogue(List.of("delphi-council",
            "synthetic-faction"));
    /** The role catalogue as {@code application.yaml} configures it, with the faction list of CEN. */
    private static final RoleCatalogue CATALOGUE = new RoleCatalogue(List.of(EditorCallerFactory.EDITOR_ROLE),
            Map.of(EditorCallerFactory.EDITOR_ROLE, EditorCallerFactory.FACTION_PREFIX),
            new CenSecurityConfig().cenEditorScopes(FACTIONS).closedScopes());
    private static final RoleGroupAuthorities EDITORS = groups("/cen/");

    private static RoleGroupAuthorities groups(final String parent) {
        return new RoleGroupAuthorities(new RoleGroupMapping(CATALOGUE, parent), "groups");
    }

    /** The authorities of the faction editor groups among the groups of a login. */
    private static Set<GrantedAuthority> factionAuthorities(final RoleGroupAuthorities groups,
                                                            final Collection<? extends GrantedAuthority> login) {
        return groups.authoritiesOf(groups.rolesOfUsers(login).stream()
                .filter(role -> CATALOGUE.familyOf(role).isPresent()).toList());
    }

    private static UserProfileLoginAuthoritiesMapper login(final SignedIn signedIn) {
        UserProfileLogin login = mock(UserProfileLogin.class);
        when(login.signIn(any())).thenReturn(signedIn);
        return new UserProfileLoginAuthoritiesMapper(EDITORS, login, "preferred_username", Optional::empty);
    }

    private static OidcUserAuthority oidcUser(final List<String> groups) {
        return new OidcUserAuthority(new OidcIdToken("syn-token", Instant.now(), Instant.now().plusSeconds(600),
                Map.of("iss", "https://sso.example.invalid/realms/syn", "sub", "syn", "groups", groups)));
    }

    /** The names without the authority of the OIDC user. */
    private static Set<String> roleNames(final Collection<? extends GrantedAuthority> authorities) {
        Set<String> result = names(authorities);
        result.remove("OIDC_USER");
        return result;
    }

    private static OAuth2UserAuthority user(final Object groups) {
        return new OAuth2UserAuthority(groups == null ? Map.of("sub", "syn") : Map.of("sub", "syn", "groups", groups));
    }

    private static Set<String> names(final Collection<? extends GrantedAuthority> authorities) {
        return authorities.stream().map(GrantedAuthority::getAuthority)
                .collect(java.util.stream.Collectors.toCollection(java.util.TreeSet::new));
    }

    @Test
    void onlyTheExactPathsOfKnownFactionsGrantAFactionRole() {
        List<GrantedAuthority> login = List.of(new SimpleGrantedAuthority("OIDC_USER"),
                user(Arrays.asList("/cen/editor/synthetic-faction", "/cen/editor/unknown-faction",
                        "/cen/editor/delphi-council/deeper", "/CEN/editor/delphi-council", " /cen/editor/delphi-council",
                        "/other/editor/delphi-council", "/cen/editor", null)));

        assertThat(names(factionAuthorities(EDITORS, login))).containsExactly("ROLE_EDITOR_synthetic-faction");
        assertThat(factionAuthorities(EDITORS, List.of(user("/cen/editor/delphi-council")))).extracting(
                GrantedAuthority::getAuthority).containsExactly("ROLE_EDITOR_delphi-council");
        assertThat(factionAuthorities(EDITORS, List.of(user(42)))).isEmpty();
        assertThat(factionAuthorities(EDITORS, List.of(user(null)))).isEmpty();
    }

    @Test
    void theParentIsNormalisedAndMayBeEmpty() {
        assertThat(factionAuthorities(groups("cen"), List.of(user("/cen/editor/delphi-council")))).hasSize(1);
        assertThat(factionAuthorities(groups(null), List.of(user("/editor/delphi-council")))).hasSize(1);
        assertThat(factionAuthorities(groups(" / "), List.of(user("/editor/delphi-council")))).hasSize(1);
    }

    @Test
    void theLoginMapperAddsFactionRolesExceptForALockedProfile() {
        List<GrantedAuthority> login = List.of(oidcUser(List.of("/cen/editor", "/cen/editor/synthetic-faction")));
        UUID profile = UUID.randomUUID();

        assertThat(roleNames(login(new SignedIn(profile, Set.of("editor", "editor/synthetic-faction"), true))
                .mapAuthorities(login))).containsExactly("ROLE_EDITOR", "ROLE_EDITOR_synthetic-faction",
                UserProfileAuthority.AUTHORITY);
        assertThat(roleNames(login(new SignedIn(profile, Set.of("editor/synthetic-faction"), true))
                .mapAuthorities(login))).containsExactly("ROLE_EDITOR_synthetic-faction",
                UserProfileAuthority.AUTHORITY);
        assertThat(roleNames(login(new SignedIn(profile, Set.of("editor", "editor/synthetic-faction"), false))
                .mapAuthorities(login))).containsExactly(UserProfileAuthority.AUTHORITY);
        assertThatThrownBy(() -> new UserProfileLoginAuthoritiesMapper(EDITORS, null, "preferred_username",
                Optional::empty)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void anInactiveProfileGetsNoFactionRoleAtARefreshAndEditsNothing() {
        UUID profile = UUID.randomUUID();

        // the faction authorities are roles of the catalogue, so the check of the profile state of torg-security
        // strips them from a locked or closed profile like ROLE_EDITOR
        assertThat(CATALOGUE.roleOfAuthority("ROLE_EDITOR_synthetic-faction")).contains("editor/synthetic-faction");
        assertThat(CATALOGUE.roleOfAuthority("ROLE_EDITOR")).contains("editor");

        // a faction authority that is still there edits nothing either
        EditorCaller caller = new EditorCallerFactory(FACTIONS).from(new TestingAuthenticationToken("syn", null,
                List.of(new SimpleGrantedAuthority("ROLE_EDITOR_synthetic-faction"),
                        new UserProfileAuthority(profile, false), new SimpleGrantedAuthority("ROLE_EDITOR"))));
        assertThat(caller.profileId()).isEqualTo(profile);
        assertThat(caller.isEditor()).isFalse();
        assertThat(caller.mayEdit("synthetic-faction")).isFalse();
    }

    @Test
    void theAuthoritiesBecomeTheEditorOfTheUseCases() {
        EditorCallerFactory callers = new EditorCallerFactory(FACTIONS);
        UUID profile = UUID.randomUUID();

        assertThat(callers.from(null).isEditor()).isFalse();
        TestingAuthenticationToken anonymous = new TestingAuthenticationToken("syn", null, "ROLE_EDITOR");
        anonymous.setAuthenticated(false);
        assertThat(callers.from(anonymous).isEditor()).isFalse();

        EditorCaller caller = callers.from(new TestingAuthenticationToken("syn", null,
                List.of(new UserProfileAuthority(profile, true), new SimpleGrantedAuthority("ROLE_EDITOR_synthetic-faction"),
                        new SimpleGrantedAuthority("ROLE_EDITOR_unknown-faction"), new SimpleGrantedAuthority("ROLE_READER"))));
        assertThat(caller.profileId()).isEqualTo(profile);
        assertThat(caller.allFactions()).isFalse();
        assertThat(caller.factions()).containsExactly("synthetic-faction");

        assertThat(callers.from(new TestingAuthenticationToken("syn", null, "ROLE_EDITOR")).allFactions()).isTrue();
        assertThat(callers.from(new TestingAuthenticationToken("syn", null,
                List.<GrantedAuthority>of(() -> null))).isEditor()).isFalse();
    }

    @Test
    void theLoginIsOidcWithARegistrationAndTheSsoProfileNeedsOne() {
        MockEnvironment plain = new MockEnvironment();
        MockEnvironment sso = new MockEnvironment();
        sso.setActiveProfiles("sso");
        InMemoryClientRegistrationRepository registrations = new InMemoryClientRegistrationRepository(
                CenOidcLoginIT.registration());

        assertThat(CenSecurityConfig.oidcLogin(registrations, sso)).isTrue();
        assertThat(CenSecurityConfig.oidcLogin(null, plain)).isFalse();
        assertThatThrownBy(() -> CenSecurityConfig.oidcLogin(null, sso)).isInstanceOf(IllegalStateException.class);
    }
}
