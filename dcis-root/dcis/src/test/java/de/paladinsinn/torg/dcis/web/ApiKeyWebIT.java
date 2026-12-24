/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.TestSsoRegistration;
import de.paladinsinn.torg.dcis.TestcontainersConfiguration;
import de.paladinsinn.torg.dcis.api.security.ApiKeyAuthenticationFilter;
import de.paladinsinn.torg.dcis.application.port.in.LoginIdentity;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileLogin;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The API keys tab of a user profile (ADR-061): the owner, judges, and admins see the tab and the keys, only the owner
 * creates keys, the form validates the
 * description and the expiry, the new key shows once and never again, the table holds only its hash, and the owner
 * revokes a key with confirmation. The profiles are created through the login use case with synthetic identities and
 * names of their own. The context is the one of {@code UserProfileWebIT} (ADR-050).
 */
@SpringBootTest
@Import({TestcontainersConfiguration.class, TestSsoRegistration.class})
class ApiKeyWebIT {
    private static final String ISSUER = "https://sso.example.invalid/realms/syn";
    private static final Pattern SECRET = Pattern.compile("dcis_[0-9a-f]{8}_[A-Za-z0-9_-]{43}");

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private UserProfileLogin login;
    @Autowired
    private JdbcTemplate jdbc;

    private MockMvc mvc;
    private String run;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        run = UUID.randomUUID().toString().substring(0, 8);
    }

    private UUID profile(final String userName, final String... roles) {
        Set<String> names = new java.util.HashSet<>(Set.of(roles));
        names.add("HANDLER");
        return login.signIn(new LoginIdentity(ISSUER, "sub-" + userName, userName, "SYN " + userName, null,
                names)).profileId();
    }

    /** The web login with the id of the user profile, like the login mapper (ADR-056). */
    private static RequestPostProcessor as(final String userName, final UUID profile, final String... roles) {
        List<GrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority("ROLE_HANDLER"));
        for (String role : roles) {
            authorities.add(new SimpleGrantedAuthority("ROLE_" + role));
        }
        authorities.add(new de.paladinsinn.torg.dcis.security.UserProfileAuthority(profile));
        return oidcLogin().idToken(token -> token.subject("sub-" + userName).claim("iss", ISSUER)
                .claim("preferred_username", userName)).authorities(authorities);
    }

    private static String keys(final UUID profile) {
        return "/user-profile/" + profile + "/api-keys";
    }

    @Test
    void theOwnerJudgesAndAdminsSeeTheTab() throws Exception {
        String owner = "syn-keys-owner-" + run;
        UUID profile = profile(owner);
        String other = "syn-keys-other-" + run;
        UUID otherProfile = profile(other);

        mvc.perform(get("/user-profile/" + profile).with(as(owner, profile)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"dcis-tab-api-keys\"")))
                .andExpect(content().string(containsString("hx-get=\"" + keys(profile) + "\"")))
                .andExpect(content().string(containsString("hx-trigger=\"click once\"")));
        mvc.perform(get("/user-profile/" + profile).queryParam("tab", "api-keys").with(as(owner, profile)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"dcis-pane-api-keys\" role=\"tabpanel\"")))
                .andExpect(content().string(containsString("hx-trigger=\"load\"")));
        // An admin sees and revokes the keys of another user, but creates none for the user.
        mvc.perform(get("/user-profile/" + profile).queryParam("tab", "api-keys")
                        .with(as(other, otherProfile, "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("dcis-tab-api-keys")));
        mvc.perform(get(keys(profile)).with(as(other, otherProfile, "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(keys(profile) + "/new"))));
        mvc.perform(get(keys(profile) + "/new").with(as(other, otherProfile, "ADMIN")))
                .andExpect(status().isForbidden());
        mvc.perform(post(keys(profile)).with(as(other, otherProfile, "ADMIN")).with(csrf())
                        .param("description", "SYN foreign"))
                .andExpect(status().isForbidden());
        // An orga sees the profile of another user only if it is public, and never its keys.
        mvc.perform(get(keys(profile)).with(as(other, otherProfile, "ORGA")))
                .andExpect(status().is3xxRedirection());
        mvc.perform(get("/user-profile/" + otherProfile).with(as(owner, profile)))
                .andExpect(content().string(not(containsString("dcis-tab-api-keys"))));
        // Anonymous visitors are led to the login.
        mvc.perform(get(keys(profile))).andExpect(status().isSeeOther());
        // A profile that does not exist answers like a hidden one.
        mvc.perform(get(keys(UUID.randomUUID())).with(as(owner, profile))).andExpect(status().is3xxRedirection());
    }

    @Test
    void theOwnerCreatesAKeyThatShowsOnceAndRevokesIt() throws Exception {
        String owner = "syn-keys-create-" + run;
        UUID profile = profile(owner);

        mvc.perform(get(keys(profile)).with(as(owner, profile)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"" + keys(profile) + "/new\"")));
        mvc.perform(get(keys(profile) + "/new").with(as(owner, profile)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"expires\" type=\"date\"")));

        String expires = LocalDate.now(ZoneOffset.UTC).plusDays(30).toString();
        String page = mvc.perform(post(keys(profile)).with(as(owner, profile)).with(csrf())
                        .param("description", "SYN build server " + run).param("expires", expires))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(content().string(containsString(ApiKeyAuthenticationFilter.HEADER)))
                .andReturn().getResponse().getContentAsString();
        Matcher secret = SECRET.matcher(page);
        assertThat(secret.find()).isTrue();
        String key = secret.group();

        // The table holds the prefix and the hash, never the key; the list shows the prefix only.
        assertThat(jdbc.queryForObject("select count(*) from dcis_api_key where owner_profile_id = ? and prefix = ?",
                Integer.class, profile, key.substring(0, 13))).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from dcis_api_key where secret_hash = ?", Integer.class, key))
                .isZero();
        String list = mvc.perform(get(keys(profile)).with(as(owner, profile)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(key.substring(0, 13))))
                .andExpect(content().string(containsString("SYN build server " + run)))
                .andReturn().getResponse().getContentAsString();
        assertThat(list).doesNotContain(key);

        UUID id = jdbc.queryForObject("select id from dcis_api_key where prefix = ?", UUID.class,
                key.substring(0, 13));
        mvc.perform(post(keys(profile) + "/" + id + "/delete").with(as(owner, profile)).with(csrf()))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrl("/user-profile/" + profile + "?tab=api-keys"));
        assertThat(jdbc.queryForObject("select count(*) from dcis_api_key where id = ?", Integer.class, id)).isZero();
        // A revoked or foreign key is not found.
        mvc.perform(post(keys(profile) + "/" + id + "/delete").with(as(owner, profile)).with(csrf()))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    void theFormRejectsAMissingDescriptionAndABadExpiry() throws Exception {
        String owner = "syn-keys-form-" + run;
        UUID profile = profile(owner);

        mvc.perform(post(keys(profile)).with(as(owner, profile)).with(csrf())
                        .param("description", " ").param("expires", "2020-01-01"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("id=\"ak-errors\"")))
                .andExpect(content().string(containsString("aria-invalid=\"true\"")));
        mvc.perform(post(keys(profile)).with(as(owner, profile)).with(csrf())
                        .param("description", "SYN").param("expires", "tomorrow"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("value=\"tomorrow\"")));
        assertThat(jdbc.queryForObject("select count(*) from dcis_api_key where owner_profile_id = ?", Integer.class,
                profile)).isZero();
    }

    private UUID keyId(final UUID profile) {
        return jdbc.queryForObject("select id from dcis_api_key where owner_profile_id = ?", UUID.class, profile);
    }

    private List<String> roles(final UUID key) {
        return jdbc.queryForList("select role from dcis_api_key_role where api_key_id = ? order by role", String.class,
                key);
    }

    @Test
    void theNewFormOffersTheOwnRolesAndProposesTheLatestDayOfTheStandardLifetime() throws Exception {
        String owner = "syn-keys-preset-" + run;
        UUID profile = profile(owner, "JUDGE");
        String latest = LocalDate.now(ZoneOffset.UTC).plusYears(2).minusDays(1).toString();

        String form = mvc.perform(get(keys(profile) + "/new").with(as(owner, profile, "JUDGE")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(form).contains("id=\"ak-role-HANDLER\" value=\"HANDLER\" checked")
                .contains("id=\"ak-role-JUDGE\" value=\"JUDGE\">")
                .doesNotContain("ak-role-ADMIN")
                .contains("value=\"" + latest + "\"").contains("max=\"" + latest + "\"")
                .doesNotContain("name=\"rateLimit\"");
    }

    @Test
    void theOwnerCreatesAKeyWithRolesAndChangesRolesAndExpiry() throws Exception {
        String owner = "syn-keys-roles-" + run;
        UUID profile = profile(owner, "COMMANDER");
        String expires = LocalDate.now(ZoneOffset.UTC).plusDays(30).toString();

        mvc.perform(post(keys(profile)).with(as(owner, profile, "COMMANDER")).with(csrf())
                        .param("description", "SYN roles " + run).param("roles", "HANDLER", "COMMANDER")
                        .param("expires", expires))
                .andExpect(status().isOk());
        UUID key = keyId(profile);
        assertThat(roles(key)).containsExactly("COMMANDER", "HANDLER");
        assertThat(jdbc.queryForObject("select rate_limit from dcis_api_key where id = ?", Integer.class, key))
                .isEqualTo(-1);

        mvc.perform(get(keys(profile)).with(as(owner, profile, "COMMANDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"" + keys(profile) + "/" + key + "/edit\"")));
        mvc.perform(get(keys(profile) + "/" + key + "/edit").with(as(owner, profile, "COMMANDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"" + expires + "\"")))
                .andExpect(content().string(containsString("id=\"ak-role-COMMANDER\" value=\"COMMANDER\" checked")))
                .andExpect(content().string(not(containsString("name=\"rateLimit\""))));

        // An extension within the maximum, counted from today, and fewer roles.
        String extended = LocalDate.now(ZoneOffset.UTC).plusYears(1).toString();
        mvc.perform(post(keys(profile) + "/" + key).with(as(owner, profile, "COMMANDER")).with(csrf())
                        .param("description", "SYN renamed " + run).param("roles", "HANDLER")
                        .param("expires", extended).param("rateLimit", "5"))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrl("/user-profile/" + profile + "?tab=api-keys"));
        assertThat(roles(key)).containsExactly("HANDLER");
        assertThat(jdbc.queryForObject("select description from dcis_api_key where id = ?", String.class, key))
                .isEqualTo("SYN renamed " + run);
        assertThat(jdbc.queryForObject("select rate_limit from dcis_api_key where id = ?", Integer.class, key))
                .as("the owner is no admin: the rate limit stays").isEqualTo(-1);

        // Beyond the maximum lifetime, a malformed date, or a role the owner does not hold: the form shows errors.
        mvc.perform(post(keys(profile) + "/" + key).with(as(owner, profile, "COMMANDER")).with(csrf())
                        .param("description", "SYN").param("expires", LocalDate.now(ZoneOffset.UTC).plusYears(3)
                                .toString()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("id=\"ak-errors\"")));
        mvc.perform(post(keys(profile) + "/" + key).with(as(owner, profile, "COMMANDER")).with(csrf())
                        .param("description", "SYN").param("expires", "soon"))
                .andExpect(status().isUnprocessableContent());
        mvc.perform(post(keys(profile) + "/" + key).with(as(owner, profile, "COMMANDER")).with(csrf())
                        .param("description", "SYN").param("roles", "ADMIN").param("expires", extended))
                .andExpect(status().isUnprocessableContent());
        assertThat(roles(key)).containsExactly("HANDLER");
    }

    @Test
    void aPrivilegedRoleRejectsAnExpiryBeyondThreeMonths() throws Exception {
        String owner = "syn-keys-judge-" + run;
        UUID profile = profile(owner, "JUDGE");

        mvc.perform(post(keys(profile)).with(as(owner, profile, "JUDGE")).with(csrf())
                        .param("description", "SYN judge").param("roles", "JUDGE")
                        .param("expires", LocalDate.now(ZoneOffset.UTC).plusMonths(6).toString()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("id=\"ak-errors\"")))
                .andExpect(content().string(containsString("aria-invalid=\"true\"")));
        mvc.perform(post(keys(profile)).with(as(owner, profile, "JUDGE")).with(csrf())
                        .param("description", "SYN judge").param("roles", "JUDGE"))
                .andExpect(status().isUnprocessableContent());
        assertThat(jdbc.queryForObject("select count(*) from dcis_api_key where owner_profile_id = ?", Integer.class,
                profile)).isZero();

        mvc.perform(post(keys(profile)).with(as(owner, profile, "JUDGE")).with(csrf())
                        .param("description", "SYN judge").param("roles", "JUDGE")
                        .param("expires", LocalDate.now(ZoneOffset.UTC).plusMonths(2).toString()))
                .andExpect(status().isOk());
        assertThat(roles(keyId(profile))).containsExactly("JUDGE");
    }

    @Test
    void onlyAnAdminChangesTheRateLimitAndAJudgeChangesNothing() throws Exception {
        String owner = "syn-keys-limit-" + run;
        UUID profile = profile(owner);
        String admin = "syn-keys-admin-" + run;
        UUID adminProfile = profile(admin, "ADMIN");
        String judge = "syn-keys-judge2-" + run;
        UUID judgeProfile = profile(judge, "JUDGE");
        mvc.perform(post(keys(profile)).with(as(owner, profile)).with(csrf())
                        .param("description", "SYN limited " + run).param("roles", "HANDLER")
                        .param("expires", LocalDate.now(ZoneOffset.UTC).plusDays(10).toString()))
                .andExpect(status().isOk());
        UUID key = keyId(profile);

        // The admin sees the metadata of the key of another user and its form with the rate limit only.
        mvc.perform(get(keys(profile)).with(as(admin, adminProfile, "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("SYN limited " + run)))
                .andExpect(content().string(containsString(keys(profile) + "/" + key + "/edit")));
        mvc.perform(get(keys(profile) + "/" + key + "/edit").with(as(admin, adminProfile, "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"rateLimit\"")))
                .andExpect(content().string(not(containsString("name=\"description\""))));
        mvc.perform(post(keys(profile) + "/" + key).with(as(admin, adminProfile, "ADMIN")).with(csrf())
                        .param("rateLimit", "abc"))
                .andExpect(status().isUnprocessableContent());
        mvc.perform(post(keys(profile) + "/" + key).with(as(admin, adminProfile, "ADMIN")).with(csrf())
                        .param("rateLimit", "0"))
                .andExpect(status().isUnprocessableContent());
        mvc.perform(post(keys(profile) + "/" + key).with(as(admin, adminProfile, "ADMIN")).with(csrf())
                        .param("rateLimit", "30").param("description", "SYN hijacked").param("roles", "ADMIN"))
                .andExpect(status().isSeeOther());
        assertThat(jdbc.queryForObject("select rate_limit from dcis_api_key where id = ?", Integer.class, key))
                .isEqualTo(30);
        assertThat(jdbc.queryForObject("select description from dcis_api_key where id = ?", String.class, key))
                .as("an admin changes no details of another user").isEqualTo("SYN limited " + run);
        assertThat(roles(key)).containsExactly("HANDLER");

        // A judge lists and revokes, but changes nothing.
        mvc.perform(get(keys(profile)).with(as(judge, judgeProfile, "JUDGE")))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("/edit\""))));
        mvc.perform(get(keys(profile) + "/" + key + "/edit").with(as(judge, judgeProfile, "JUDGE")))
                .andExpect(status().isForbidden());
        mvc.perform(post(keys(profile) + "/" + key).with(as(judge, judgeProfile, "JUDGE")).with(csrf())
                        .param("rateLimit", "1"))
                .andExpect(status().isForbidden());
        // An unknown key is not found.
        mvc.perform(get(keys(profile) + "/" + UUID.randomUUID() + "/edit").with(as(owner, profile)))
                .andExpect(status().is3xxRedirection());
    }
}
