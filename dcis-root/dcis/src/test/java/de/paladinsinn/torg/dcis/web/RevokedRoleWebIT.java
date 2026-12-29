/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.security.application.port.out.IdentityProviderRolePort;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import de.paladinsinn.torg.core.security.security.UserProfileLoginAuthoritiesMapper;
import de.paladinsinn.torg.dcis.TestSsoRegistration;
import de.paladinsinn.torg.dcis.TestUserProfiles;
import de.paladinsinn.torg.dcis.TestcontainersConfiguration;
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
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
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
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * A role that an administrator revokes ends in the running web session of the DCIS (ADR-064): it authorizes no change of
 * a profile from the next request on, and the pages of the role are gone after the maximum age of the session state. A
 * role that is granted during a session needs a new login. The clock is injected, the identity provider is an in-memory
 * stand-in, and all users are synthetic.
 */
@SpringBootTest
@Import({TestcontainersConfiguration.class, TestSsoRegistration.class, RevokedRoleWebIT.MovedClock.class})
class RevokedRoleWebIT {
    private static final String ADMIN_PAGE = "/admin/system-information";
    /** The DCIS leads a signed-in user without the role to the home page with a message. */
    private static final int DENIED = 303;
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
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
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
        Map<String, Object> claims = Map.of("iss", TestUserProfiles.ISSUER, "sub", subject,
                "preferred_username", user, "groups", Arrays.stream(roles).map(role -> "/" + role).toList());
        OidcIdToken token = new OidcIdToken("token", issued, issued.plusSeconds(600), claims);
        List<GrantedAuthority> authorities = List.copyOf(loginMapper.mapAuthorities(
                List.of(new OidcUserAuthority(token))));
        UUID profileId = authorities.stream().filter(UserProfileAuthority.class::isInstance)
                .map(UserProfileAuthority.class::cast).findFirst().orElseThrow().profileId();
        return new Session(profileId, subject, oidcLogin().idToken(builder -> builder.issuedAt(issued)
                .claims(all -> all.putAll(claims))).authorities(authorities));
    }

    private int changeRoles(final Session caller, final Session target, final String... roles) throws Exception {
        return mvc.perform(post("/user-profile/" + target.profileId() + "/roles").with(caller.login()).with(csrf())
                .param("shownRoles", storedRoles(target).toArray(String[]::new)).param("roles", roles))
                .andReturn().getResponse().getStatus();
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
        Session first = login("revoke-first", "handler", "admin");
        Session second = login("revoke-second", "handler", "admin");
        assertThat(page(second, ADMIN_PAGE)).isEqualTo(200);

        assertThat(changeRoles(first, second, "handler")).isEqualTo(303);
        assertThat(storedRoles(second)).containsExactly("handler");

        assertThat(changeRoles(second, second, "handler", "admin")).as("the role never comes back").isIn(403, 404);
        assertThat(changeRoles(second, first, "handler")).isIn(403, 404);
        for (String action : List.of("/lock", "/close", "/roles/reload", "/retention-hold?hold=true")) {
            assertThat(mvc.perform(post("/user-profile/" + first.profileId() + action).with(second.login())
                    .with(csrf())).andReturn().getResponse().getStatus()).as(action).isIn(403, 404);
        }
        assertThat(storedRoles(second)).containsExactly("handler");
        assertThat(storedRoles(first)).containsExactly("admin", "handler");
        verify(identityProvider, never()).replaceRoles(eq(first.subject()), any());

        time.updateAndGet(now -> now.plus(MAX_AGE));
        assertThat(page(second, ADMIN_PAGE)).as("the admin pages after the maximum age").isEqualTo(DENIED);
        assertThat(page(first, ADMIN_PAGE)).isEqualTo(200);
        mvc.perform(get("/user-profile/" + second.profileId()).with(second.login())).andExpect(status().isOk());
    }

    @Test
    void aRoleThatIsGrantedDuringASessionNeedsANewLogin() throws Exception {
        Session admin = login("grant-admin", "admin");
        Session user = login("grant-user", "handler");
        assertThat(page(user, ADMIN_PAGE)).isEqualTo(DENIED);

        assertThat(changeRoles(admin, user, "handler", "admin")).isEqualTo(303);
        time.updateAndGet(now -> now.plus(MAX_AGE));
        assertThat(page(user, ADMIN_PAGE)).as("the running session").isEqualTo(DENIED);
        assertThat(changeRoles(user, admin, "handler")).isIn(403, 404);

        Session renewed = login("grant-user", "handler", "admin");
        assertThat(page(renewed, ADMIN_PAGE)).as("the new login").isEqualTo(200);
    }
}
