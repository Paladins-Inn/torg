/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.security;

import de.paladinsinn.torg.cen.TestcontainersConfiguration;
import de.paladinsinn.torg.core.security.application.port.out.IdentityProviderRolePort;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import de.paladinsinn.torg.core.security.security.UserProfileLoginAuthoritiesMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * A role that an administrator revokes ends in the running web session of CEN (ADR-064, ADR-065): it authorizes no
 * change of a profile from the next request on, and the admin pages and exactly the revoked faction are gone after the
 * maximum age of the session state. A role that is granted during a session needs a new login. The clock is injected,
 * the identity provider is an in-memory stand-in, and all users are synthetic.
 */
@SpringBootTest(properties = "cen.factions=delphi-council,aysle")
@Import({TestcontainersConfiguration.class, CenRevokedRoleIT.MovedClock.class})
class CenRevokedRoleIT {
    private static final String ISSUER = "https://sso.example.invalid/realms/syn";
    private static final String ADMIN_PAGE = "/admin/system-information";
    private static final String KEPT = "editor/delphi-council";
    private static final String REVOKED = "editor/aysle";
    private static final Duration MAX_AGE = Duration.ofMinutes(1);

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private UserProfileLoginAuthoritiesMapper loginMapper;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private AtomicReference<Instant> time;
    @MockitoBean
    private IdentityProviderRolePort identityProvider;

    /** The roles at the identity provider by subject. */
    private final Map<String, Set<String>> realm = new ConcurrentHashMap<>();
    /** The role authorities of the last request behind the security filter chain. */
    private final AtomicReference<List<String>> seen = new AtomicReference<>();
    private MockMvc mvc;
    private String run;

    /** The clock of the application, which only the test moves. */
    @TestConfiguration(proxyBeanMethods = false)
    static class MovedClock {
        @Bean
        AtomicReference<Instant> time() {
            return new AtomicReference<>(Instant.now().truncatedTo(ChronoUnit.MILLIS));
        }

        @Bean
        @Primary
        Clock movedClock(final AtomicReference<Instant> time) {
            InstantSource source = time::get;
            return source.withZone(ZoneOffset.UTC);
        }
    }

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity())
                .addFilters((request, response, chain) -> {
                    seen.set(SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream()
                            .map(GrantedAuthority::getAuthority).filter(name -> name.startsWith("ROLE_")).sorted()
                            .toList());
                    chain.doFilter(request, response);
                }).build();
        run = UUID.randomUUID().toString().substring(0, 8);
        when(identityProvider.roles(anyString())).thenAnswer(call -> realm.get(call.<String>getArgument(0)));
        when(identityProvider.replaceRoles(anyString(), any())).thenAnswer(call ->
                realm.put(call.getArgument(0), Set.copyOf(call.<Set<String>>getArgument(1))));
    }

    /** A web session: what the login mapper of torg-security gives the user at the login now. */
    private record Session(UUID profileId, String subject, RequestPostProcessor login) {
    }

    private Session login(final String name, final String... roles) {
        String user = name + "-" + run;
        String subject = "sub-" + user;
        realm.put(subject, Set.of(roles));
        Instant issued = time.get();
        OidcIdToken token = new OidcIdToken("token", issued, issued.plusSeconds(600), Map.of("iss", ISSUER, "sub",
                subject, "preferred_username", user, "groups",
                Arrays.stream(roles).map(role -> "/cen/" + role).toList()));
        List<GrantedAuthority> authorities = List.copyOf(loginMapper.mapAuthorities(
                List.of(new OidcUserAuthority(token))));
        UUID profileId = authorities.stream().filter(UserProfileAuthority.class::isInstance)
                .map(UserProfileAuthority.class::cast).findFirst().orElseThrow().profileId();
        return new Session(profileId, subject, authentication(new OAuth2AuthenticationToken(
                new DefaultOidcUser(authorities, token), authorities, "sso")));
    }

    private int changeRoles(final Session caller, final Session target, final String... roles) throws Exception {
        return mvc.perform(post("/user-profile/" + target.profileId() + "/roles").with(caller.login()).with(csrf())
                .param("shownRoles", storedRoles(target).toArray(String[]::new)).param("roles", roles)).andReturn().getResponse().getStatus();
    }

    private int page(final Session caller, final String path) throws Exception {
        return mvc.perform(get(path).with(caller.login())).andReturn().getResponse().getStatus();
    }

    private List<String> storedRoles(final Session session) {
        return jdbc.queryForList("SELECT role FROM torg_user_profile_role WHERE user_profile_id = ? ORDER BY role",
                String.class, session.profileId());
    }

    @Test
    void aRevokedAdministratorIsRefusedAtOnceAndLosesTheAdminPagesAfterTheMaximumAge() throws Exception {
        Session first = login("revoke-first", "admin");
        Session second = login("revoke-second", "admin", KEPT, REVOKED);
        assertThat(page(second, ADMIN_PAGE)).isEqualTo(200);

        assertThat(changeRoles(first, second, KEPT)).isEqualTo(303);
        assertThat(storedRoles(second)).containsExactly(KEPT);

        assertThat(changeRoles(second, second, KEPT, "admin")).as("the role never comes back").isIn(403, 404);
        assertThat(changeRoles(second, first, "editor")).isIn(403, 404);
        assertThat(mvc.perform(post("/user-profile/" + first.profileId() + "/lock").with(second.login()).with(csrf()))
                .andReturn().getResponse().getStatus()).isEqualTo(403);
        assertThat(storedRoles(second)).containsExactly(KEPT);
        assertThat(storedRoles(first)).containsExactly("admin");
        verify(identityProvider, never()).replaceRoles(eq(first.subject()), any());

        time.updateAndGet(now -> now.plus(MAX_AGE));
        assertThat(page(second, ADMIN_PAGE)).as("the admin pages after the maximum age").isEqualTo(403);
        assertThat(page(first, ADMIN_PAGE)).isEqualTo(200);
        assertThat(page(second, "/editor")).as("the editor area stays with the other faction").isEqualTo(200);
        assertThat(seen.get()).containsExactly("ROLE_EDITOR_delphi-council");
    }

    @Test
    void aRoleThatIsGrantedDuringASessionNeedsANewLogin() throws Exception {
        Session admin = login("grant-admin", "admin");
        Session user = login("grant-user", KEPT);
        assertThat(page(user, ADMIN_PAGE)).isEqualTo(403);

        assertThat(changeRoles(admin, user, KEPT, REVOKED, "admin")).isEqualTo(303);
        time.updateAndGet(now -> now.plus(MAX_AGE));
        assertThat(page(user, ADMIN_PAGE)).as("the running session").isEqualTo(403);
        assertThat(page(user, "/")).isEqualTo(200);
        assertThat(seen.get()).containsExactly("ROLE_EDITOR_delphi-council");

        Session renewed = login("grant-user", KEPT, REVOKED, "admin");
        assertThat(page(renewed, ADMIN_PAGE)).as("the new login").isEqualTo(200);
    }
}
