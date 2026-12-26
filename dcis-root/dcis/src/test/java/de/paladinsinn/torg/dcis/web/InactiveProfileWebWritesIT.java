/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.core.security.security.UserProfileLoginAuthoritiesMapper;
import de.paladinsinn.torg.dcis.TestSsoRegistration;
import de.paladinsinn.torg.dcis.TestUserProfiles;
import de.paladinsinn.torg.dcis.TestUserProfiles.TestUser;
import de.paladinsinn.torg.dcis.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * A locked user profile writes no DCIS data through the web UI (ADR-056, ADR-064): the session of its login carries the
 * profile, as the login mapper of torg-security sets it, but the DCIS gives it no ownership, so the form of a new
 * operative is refused. A profile locked during a running session loses its ownership too, because torg-security reads
 * the state of the profile of the session again. All users are synthetic.
 */
@SpringBootTest
@Import({TestcontainersConfiguration.class, TestSsoRegistration.class})
class InactiveProfileWebWritesIT {
    private static final String NEW_OPERATIVE = "/operative/new";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private UserProfileLogin profileLogin;
    @Autowired
    private UserProfileCommand profiles;
    @Autowired
    private UserProfileLoginAuthoritiesMapper loginMapper;
    @Autowired
    private AccountLifecycle lifecycle;

    private MockMvc mvc;
    private String run;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        run = UUID.randomUUID().toString().substring(0, 8);
    }

    private static Map<String, Object> claims(final String userName) {
        return Map.of("iss", TestUserProfiles.ISSUER, "sub", "sub-" + userName, "preferred_username", userName,
                "groups", List.of("/handler"));
    }

    /** The authorities that the login mapper of torg-security gives the user at a login now. */
    private List<GrantedAuthority> loginAuthorities(final String userName) {
        Collection<? extends GrantedAuthority> mapped = loginMapper.mapAuthorities(List.of(new OidcUserAuthority(
                new OidcIdToken("token", Instant.now(), Instant.now().plusSeconds(60), claims(userName)))));
        return List.copyOf(mapped);
    }

    /** The web session of the user with the given authorities of its login. */
    private static RequestPostProcessor session(final String userName, final List<GrantedAuthority> authorities) {
        return oidcLogin().idToken(token -> token.claims(all -> all.putAll(claims(userName))))
                .authorities(authorities);
    }

    /** The web login of the user with the authorities that the login mapper of torg-security gives it now. */
    private RequestPostProcessor login(final String userName) {
        return session(userName, loginAuthorities(userName));
    }

    private TestUser lock(final String userName) {
        TestUser admin = TestUserProfiles.signIn(profileLogin, "web-admin-" + run, "admin");
        TestUser locked = TestUserProfiles.signIn(profileLogin, userName, "handler");
        profiles.lock(locked.profileId(), new SecurityCaller(admin.profileId(), TestUserProfiles.ISSUER,
                admin.subject(), Set.of("admin")));
        return locked;
    }

    @Test
    void aLockedProfileRegistersNoOperativeInTheForm() throws Exception {
        String userName = "web-locked-" + run;
        mvc.perform(post(NEW_OPERATIVE).with(login(userName)).with(csrf())
                        .param("faction", "delphi-council").param("name", "Op-Active-" + run)
                        .param("cosm", "core-earth").param("occupation", "Pilot"))
                .andExpect(status().isSeeOther());
        lock(userName);

        mvc.perform(post(NEW_OPERATIVE).with(login(userName)).with(csrf())
                        .param("faction", "delphi-council").param("name", "Op-Locked-" + run)
                        .param("cosm", "core-earth").param("occupation", "Pilot"))
                .andExpect(status().isForbidden());
    }

    @Test
    void aProfileLockedDuringItsSessionWritesNothingAfterwards() throws Exception {
        String userName = "web-session-" + run;
        // The session of a login while the profile is active: the login mapper marks the profile as active.
        List<GrantedAuthority> atLogin = loginAuthorities(userName);
        TestUser locked = lock(userName);

        mvc.perform(post(NEW_OPERATIVE).with(session(userName, atLogin)).with(csrf())
                        .param("faction", "delphi-council").param("name", "Op-Session-" + run)
                        .param("cosm", "core-earth").param("occupation", "Pilot"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/user-profile/" + locked.profileId() + "/blacklist/edit").with(session(userName, atLogin))
                        .with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(get("/user-profile/me").with(session(userName, atLogin)))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    void aClosedOwnerStillRestoresTheOwnProfileInTheWebUi() throws Exception {
        String userName = "web-closed-" + run;
        TestUser closed = TestUserProfiles.signIn(profileLogin, userName, "handler");
        lifecycle.close(closed.profileId());

        mvc.perform(post(NEW_OPERATIVE).with(login(userName)).with(csrf())
                        .param("faction", "delphi-council").param("name", "Op-Closed-" + run)
                        .param("cosm", "core-earth").param("occupation", "Pilot"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/user-profile/" + closed.profileId() + "/restore").with(login(userName)).with(csrf()))
                .andExpect(status().is3xxRedirection());
    }
}
