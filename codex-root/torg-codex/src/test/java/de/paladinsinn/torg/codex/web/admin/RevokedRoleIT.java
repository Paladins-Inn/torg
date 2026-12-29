/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.codex.api.security.ProductOwnershipResolver;
import de.paladinsinn.torg.core.security.application.port.out.IdentityProviderRolePort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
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
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * A role that an administrator revokes ends in the running web session of the Torg Codex (ADR-064, BDD
 * {@code user-profile.feature}): it authorizes no change of a profile from the next request on, and the admin surfaces
 * and exactly the revoked publication are gone after the maximum age of the session state, while the reader ownership
 * stays. A role that is granted during a session needs a new sign-in, and an older bearer token brings no role back. The
 * clock is injected, the roles of the identity provider are an in-memory stand-in, and all data is synthetic.
 */
@lombok.RequiredArgsConstructor(onConstructor_ = @Autowired)
@TestPropertySource(properties = "torg.security.session-state.enabled=true")
@Import(RevokedRoleIT.MovedClock.class)
class RevokedRoleIT extends EditorialTestSupport {
    private static final String ADMIN_PAGE = "/admin/system-information";
    private static final String KEPT = "SYN-KEPT";
    private static final String REVOKED = "SYN-REVOKED";
    private static final String OWNED = "syn-owned";
    private static final Duration MAX_AGE = Duration.ofMinutes(1);

    private final WebApplicationContext context;
    private final JdbcTemplate db;
    private final ProductOwnershipResolver ownership;
    private final AtomicReference<Instant> time;
    @MockitoBean
    private IdentityProviderRolePort identityProvider;

    /** The roles at the identity provider by subject. */
    private final Map<String, Set<String>> realm = new ConcurrentHashMap<>();
    /** The reader ownership of the last request behind the security filter chain. */
    private final AtomicReference<Set<String>> owned = new AtomicReference<>();
    private MockMvc mvc;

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
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity())
                .addFilters((request, response, chain) -> {
                    owned.set(ownership.resolve());
                    chain.doFilter(request, response);
                }).build();
        when(identityProvider.roles(anyString())).thenAnswer(call -> realm.get(call.<String>getArgument(0)));
        when(identityProvider.replaceRoles(anyString(), any())).thenAnswer(call ->
                realm.put(call.getArgument(0), Set.copyOf(call.<Set<String>>getArgument(1))));
    }

    /** Adds the reader ownership of a DriveThruRPG library to the session, as the library sync does. */
    private static void own(final MockHttpSession session) {
        String key = HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY;
        OAuth2AuthenticationToken login = (OAuth2AuthenticationToken) ((SecurityContext) session.getAttribute(key))
                .getAuthentication();
        List<GrantedAuthority> authorities = new ArrayList<>(login.getAuthorities());
        authorities.add(new SimpleGrantedAuthority("ROLE_" + OWNED));
        session.setAttribute(key, new SecurityContextImpl(new OAuth2AuthenticationToken(login.getPrincipal(),
                authorities, login.getAuthorizedClientRegistrationId())));
    }

    private int changeRoles(final MockHttpSession caller, final UUID target, final String... roles) throws Exception {
        return mvc.perform(post("/user-profile/" + target + "/roles").session(caller).with(csrf())
                .param("shownRoles", storedRoles(target).toArray(String[]::new)).param("roles", roles)).andReturn().getResponse().getStatus();
    }

    private int page(final MockHttpSession session, final String path) throws Exception {
        return mvc.perform(get(path).session(session)).andReturn().getResponse().getStatus();
    }

    private List<String> storedRoles(final UUID profile) {
        return db.queryForList("select role from torg_user_profile_role where user_profile_id = ? order by role",
                String.class, profile);
    }

    @Test
    void aRevokedAdministratorIsRefusedAtOnceAndLosesTheAdminSurfacesAfterTheMaximumAge() throws Exception {
        String subject = "revoked-second";
        MockHttpSession first = browserLogin(mvc, "revoked-first", "revoked-first", List.of(ADMIN));
        MockHttpSession second = browserLogin(mvc, subject, subject,
                List.of(ADMIN, editorRole(KEPT), editorRole(REVOKED)));
        own(second);
        UUID firstId = profileId(db, "revoked-first");
        UUID secondId = profileId(db, subject);
        realm.put("revoked-first", Set.of("admin"));
        realm.put(subject, Set.of("admin", "editors/" + KEPT, "editors/" + REVOKED));
        assertThat(page(second, ADMIN_PAGE)).isEqualTo(200);

        assertThat(changeRoles(first, secondId, "editors/" + KEPT)).isIn(302, 303);
        assertThat(storedRoles(secondId)).containsExactly("editors/" + KEPT);

        assertThat(changeRoles(second, secondId, "editors/" + KEPT, "admin")).as("the role never comes back")
                .isIn(403, 404);
        assertThat(changeRoles(second, firstId, "chief-editor")).isIn(403, 404);
        assertThat(mvc.perform(get("/api/admin/user-profile").accept(MEDIA_TYPE).header("Authorization",
                "Bearer " + accessToken(subject, subject, List.of(ADMIN)))).andReturn().getResponse().getStatus())
                .as("an older bearer token").isIn(403, 404);
        assertThat(storedRoles(secondId)).containsExactly("editors/" + KEPT);
        assertThat(storedRoles(firstId)).containsExactly("admin");
        verify(identityProvider, never()).replaceRoles(eq("revoked-first"), any());

        time.updateAndGet(now -> now.plus(MAX_AGE));
        assertThat(page(second, ADMIN_PAGE)).as("the admin surfaces after the maximum age").isEqualTo(403);
        assertThat(page(first, ADMIN_PAGE)).isEqualTo(200);
        assertThat(page(second, "/admin/catalog/spells")).as("the editor of the other publication").isEqualTo(200);
        assertThat(page(second, "/user-profile/" + secondId)).isEqualTo(200);
        assertThat(owned.get()).as("the reader ownership stays, and no editorial role grants one")
                .containsExactly(OWNED);

        assertThat(changeRoles(first, secondId)).isIn(302, 303);
        time.updateAndGet(now -> now.plus(MAX_AGE));
        assertThat(page(second, "/admin/catalog/spells")).as("no editorial role is left").isEqualTo(403);
        owned.set(Set.of());
        assertThat(page(second, "/user-profile/" + secondId)).isEqualTo(200);
        assertThat(owned.get()).containsExactly(OWNED);
    }

    @Test
    void aRoleThatIsGrantedDuringASessionNeedsANewSignIn() throws Exception {
        MockHttpSession admin = browserLogin(mvc, "granted-admin", "granted-admin", List.of(ADMIN));
        MockHttpSession user = browserLogin(mvc, "granted-user", "granted-user", List.of());
        realm.put("granted-user", Set.of());
        UUID userId = profileId(db, "granted-user");
        assertThat(page(user, ADMIN_PAGE)).isEqualTo(403);

        assertThat(changeRoles(admin, userId, "admin")).isIn(302, 303);
        time.updateAndGet(now -> now.plus(MAX_AGE));
        assertThat(page(user, ADMIN_PAGE)).as("the running session").isEqualTo(403);

        MockHttpSession renewed = browserLogin(mvc, "granted-user", "granted-user", List.of(ADMIN));
        assertThat(page(renewed, ADMIN_PAGE)).as("the new sign-in").isEqualTo(200);
    }
}
