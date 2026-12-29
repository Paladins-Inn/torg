/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.admin;

import de.paladinsinn.torg.cen.TestcontainersConfiguration;
import de.paladinsinn.torg.core.application.paging.PageSize;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCaller;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCommand;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationDraft;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationQuery;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformation;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The system information of CEN with the running application (ADR-059, ADR-065): the bar on the pages of the readers,
 * the editors, and the administrators; the access of a reader, an editor, an administrator, and both; the links of the
 * banner; and every route of the admin pages. The function itself is tested in {@code torg-content}.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class SystemInformationAdminIT {
    private static final String BASE = "/admin/system-information";
    private static final String BAR = "id=\"torg-system-information\"";
    private static final String ISSUER = "https://sso.example.invalid/realms/syn";
    private static final String TEXT = "SYN-SI maintenance";
    private static final SystemInformationCaller CORE = new SystemInformationCaller("syn-core", true);
    private static final RequestPostProcessor ADMIN = login("syn-admin", "ROLE_ADMIN");
    private static final RequestPostProcessor EDITOR = login("syn-editor", "ROLE_EDITOR");
    private static final RequestPostProcessor BOTH = login("syn-both", "ROLE_ADMIN", "ROLE_EDITOR_synthetic-faction");
    private static final RequestPostProcessor USER = login("syn-reader", "ROLE_READER");

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private SystemInformationCommand command;
    @Autowired
    private SystemInformationQuery query;
    @Autowired
    private JdbcTemplate jdbc;

    private MockMvc mvc;

    private static RequestPostProcessor login(final String name, final String... authorities) {
        return user(name).authorities(java.util.Arrays.stream(authorities).map(SimpleGrantedAuthority::new).toList());
    }

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        removeMessages();
    }

    @AfterEach
    void removeMessages() {
        // the bar forgets its message, and no old message stays
        command.withdraw(CORE);
        jdbc.update("DELETE FROM torg_system_information_text");
        jdbc.update("DELETE FROM torg_system_information");
    }

    private SystemInformation publish(final String text) {
        return command.publish(new SystemInformationDraft(Map.of("en", text, "de", text + " deutsch"), null, null),
                CORE);
    }

    private String page(final MockHttpServletRequestBuilder request, final int status) throws Exception {
        return mvc.perform(request.header("Accept-Language", "en-GB")).andExpect(status().is(status)).andReturn()
                .getResponse().getContentAsString();
    }

    private static String main(final String html) {
        return html.substring(html.indexOf("<main"), html.indexOf("</main>"));
    }

    private static String banner(final String html) {
        return html.substring(html.indexOf("<header"), html.indexOf("</header>"));
    }

    // The bar

    @Test
    void everyVisitorSeesTheBarOnEveryPageWhileThereIsAMessage() throws Exception {
        assertThat(page(get("/"), 200)).doesNotContain(BAR);
        publish("**" + TEXT + "** [status](https://status.example.org)<script>alert(1)</script>");

        String home = page(get("/"), 200);
        assertThat(home).contains(BAR, "role=\"region\" aria-label=\"System information\"",
                "<strong>" + TEXT + "</strong>", "href=\"https://status.example.org\"").doesNotContain("<script>alert");
        // behind the skip link and above the banner, the ticker, and the content
        assertThat(home.indexOf(BAR)).isGreaterThan(home.indexOf("cen-skip-link")).isLessThan(home.indexOf("<header"));
        assertThat(page(get("/articles/imprint"), 200)).contains(BAR);
        assertThat(page(get("/").param("faction", "unknown"), 404)).contains(BAR);
        assertThat(page(get("/editor").with(EDITOR), 200)).contains(BAR);
        assertThat(page(get(BASE).with(ADMIN), 200)).contains(BAR);
        assertThat(mvc.perform(get("/").header("Accept-Language", "de")).andReturn().getResponse()
                .getContentAsString()).contains(" deutsch", "aria-label=\"Systeminformation\"");

        command.withdraw(CORE);
        assertThat(page(get("/"), 200)).doesNotContain(BAR);
    }

    // The access

    @ParameterizedTest
    @ValueSource(strings = {"", "/history", "/new", "/00000000-0000-4000-8000-000000000001",
        "/00000000-0000-4000-8000-000000000001/edit"})
    void onlyAnAdministratorOpensTheAdminPages(final String path) throws Exception {
        for (RequestPostProcessor other : List.of(EDITOR, USER)) {
            mvc.perform(get(BASE + path).with(other)).andExpect(status().isForbidden());
        }
        mvc.perform(get(BASE + path)).andExpect(status().isForbidden());
        int expected = path.length() > 10 ? 404 : 200;
        mvc.perform(get(BASE + path).with(ADMIN)).andExpect(status().is(expected));
        mvc.perform(get(BASE + path).with(BOTH)).andExpect(status().is(expected));
    }

    @Test
    void nobodyElseChangesAMessageAndEveryChangeNeedsTheCsrfToken() throws Exception {
        SystemInformation current = publish(TEXT);
        for (String path : List.of("/new", "/delete", "/" + current.getId() + "/edit")) {
            mvc.perform(post(BASE + path).with(EDITOR).with(csrf()).param("texts[en]", "SYN-SI foreign"))
                    .andExpect(status().isForbidden());
            mvc.perform(post(BASE + path).with(ADMIN).param("texts[en]", "SYN-SI forged"))
                    .andExpect(status().isForbidden());
        }
        assertThat(query.findCurrent().orElseThrow().getTexts()).containsEntry("en", TEXT);
    }

    @Test
    void theRolesAreSeparateAndAnInactiveProfileAdministratesNothing() throws Exception {
        mvc.perform(get("/editor").with(ADMIN)).andExpect(status().isForbidden());
        mvc.perform(get(BASE).with(user("syn-locked").authorities(List.<GrantedAuthority>of(
                new SimpleGrantedAuthority("ROLE_ADMIN"), new UserProfileAuthority(UUID.randomUUID(), false)))))
                .andExpect(status().isForbidden());
    }

    @Test
    void theRestApiOfTheSharedFunctionIsNoPartOfCen() throws Exception {
        publish(TEXT);
        mvc.perform(get("/api/system-information/current").with(ADMIN)).andExpect(status().isForbidden());
        mvc.perform(get("/api/system-information/current")).andExpect(status().isForbidden());
    }

    // The links of the banner

    @Test
    void theBannerLinksThePagesOfTheRolesOnPublicPagesToo() throws Exception {
        String workList = ">Work list</a>";
        String information = "href=\"" + BASE + "\">System information</a>";
        String signOut = "action=\"/logout\"";

        assertThat(banner(page(get("/"), 200))).doesNotContain(workList, information, signOut);
        assertThat(banner(page(get("/").with(USER), 200))).doesNotContain(workList, information, signOut);
        assertThat(banner(page(get("/").with(EDITOR), 200))).contains(workList, signOut, "name=\"_csrf\"")
                .doesNotContain(information);
        assertThat(banner(page(get("/").with(ADMIN), 200))).contains(information, signOut).doesNotContain(workList);
        assertThat(banner(page(get("/articles/imprint").with(BOTH), 200))).contains(workList, information, signOut);
        assertThat(banner(page(get(BASE).with(ADMIN), 200))).contains(information, signOut);
    }

    @Test
    void aPublicPageCreatesNoSessionForAReader() throws Exception {
        assertThat(mvc.perform(get("/")).andReturn().getRequest().getSession(false)).isNull();
    }

    // The admin pages

    private MockHttpServletRequestBuilder form(final String path, final String text) {
        return post(BASE + path).with(ADMIN).with(csrf()).param("texts[en]", text).param("startDate", "")
                .param("endDate", "");
    }

    @Test
    void anAdministratorCreatesChangesAndDeletesTheMessage() throws Exception {
        assertThat(page(get(BASE).with(ADMIN), 200)).contains("There is no current system information.",
                "<h1 class=\"cen-page-title\">System information</h1>",
                "href=\"" + BASE + "\" aria-current=\"page\"");
        assertThat(page(get(BASE + "/new").with(ADMIN), 200)).contains("name=\"texts[en]\"", "name=\"texts[de]\"",
                "name=\"texts[fr]\"", "name=\"texts[es]\"", "action=\"" + BASE + "/new\"",
                "href=\"" + BASE + "/new\" aria-current=\"page\"");

        MockHttpSession session = new MockHttpSession();
        mvc.perform(form("/new", TEXT).session(session)).andExpect(redirectedUrl(BASE));
        assertThat(page(get(BASE).with(ADMIN).session(session), 200)).contains("data-torg-toast-code=\"system-information.notice.saved\"", "The system information is saved.",
                TEXT, "syn-admin", "bootstrap.bundle.min.js", "action=\"" + BASE + "/delete\"");
        // the result shows once
        assertThat(page(get(BASE).with(ADMIN).session(session), 200)).doesNotContain("is saved.");

        SystemInformation current = query.findCurrent().orElseThrow();
        assertThat(current.getAuthor()).isEqualTo("syn-admin");
        String detail = BASE + "/" + current.getId();
        assertThat(page(get(detail).with(ADMIN), 200)).contains(TEXT, "href=\"" + detail + "/edit\"");
        assertThat(page(get(detail + "/edit").with(ADMIN), 200)).contains(">" + TEXT + "</textarea>",
                "name=\"version\" value=\"" + current.getVersion() + "\"");

        mvc.perform(form("/" + current.getId() + "/edit", "SYN-SI changed").param("version", "" + current.getVersion())
                .param("texts[de]", "SYN-SI geändert")).andExpect(redirectedUrl(detail));
        assertThat(page(get("/"), 200)).contains("SYN-SI changed");

        mvc.perform(post(BASE + "/delete").with(ADMIN).with(csrf()).session(session)).andExpect(redirectedUrl(BASE));
        assertThat(page(get(BASE).with(ADMIN).session(session), 200)).contains("The system information is deleted.",
                "There is no current system information.");
        assertThat(page(get(detail).with(ADMIN), 200)).contains("SYN-SI changed", "href=\"" + BASE + "/history\"")
                .doesNotContain("system-information-delete-modal");
        assertThat(page(post(BASE + "/delete").with(ADMIN).with(csrf()), 404)).contains("Page not found");
    }

    /** The session of an OpenID Connect login of an administrator with a user profile. */
    private static RequestPostProcessor session(final UUID profile) {
        OidcIdToken token = new OidcIdToken("syn-token", Instant.now(), Instant.now().plusSeconds(600),
                Map.of("iss", ISSUER, "sub", "sub-" + profile, "preferred_username", "syn-login"));
        List<GrantedAuthority> authorities = List.of(new UserProfileAuthority(profile, true),
                new SimpleGrantedAuthority("ROLE_ADMIN"));
        return authentication(new OAuth2AuthenticationToken(
                new DefaultOidcUser(authorities, token, "preferred_username"), authorities, "sso"));
    }

    @Test
    void theAuthorIsTheNameOfTheProfileOrElseTheUserNameOfTheLogin() throws Exception {
        List<UUID> profiles = new ArrayList<>();
        for (String name : List.of("SYN Administrator", " ")) {
            UUID id = UUID.randomUUID();
            profiles.add(id);
            jdbc.update("INSERT INTO torg_user_profile (id, version, created, modified, issuer, subject, user_name,"
                    + " name, publicly_visible) VALUES (?, 0, now(), now(), ?, ?, ?, ?, false)", id, ISSUER,
                    "sub-" + id, "user-" + id, name);
            jdbc.update("INSERT INTO torg_user_profile_role (user_profile_id, role) VALUES (?, 'admin')", id);
        }
        try {
            for (UUID id : profiles) {
                mvc.perform(post(BASE + "/new").with(csrf()).param("texts[en]", TEXT).with(session(id)))
                        .andExpect(redirectedUrl(BASE));
                assertThat(query.findCurrent().orElseThrow().getAuthor())
                        .isEqualTo(id.equals(profiles.getFirst()) ? "SYN Administrator" : "syn-login");
            }
        } finally {
            profiles.forEach(id -> jdbc.update("DELETE FROM torg_user_profile WHERE id = ?", id));
        }
    }

    @Test
    void anInvalidFormComesBackWithItsErrorsAndTheText() throws Exception {
        String missing = page(form("/new", " ").param("texts[de]", "SYN-SI nur deutsch"), 422);
        assertThat(missing).contains("This value is required.", ">SYN-SI nur deutsch</textarea>",
                "aria-invalid=\"true\"");
        String period = page(post(BASE + "/new").with(ADMIN).with(csrf()).param("texts[en]", TEXT)
                .param("startDate", "2026-12-24").param("endDate", "2026-12-23"), 422);
        assertThat(period).contains("The end must be after the start.", ">" + TEXT + "</textarea>");
        String dates = page(post(BASE + "/new").with(ADMIN).with(csrf()).param("texts[en]", TEXT)
                .param("startDate", "tomorrow").param("endDate", "never"), 422);
        assertThat(main(dates)).contains("system-information-start-error", "system-information-end-error",
                "The date is not valid.");

        SystemInformation current = publish(TEXT);
        String edit = "/" + current.getId() + "/edit";
        assertThat(page(form(edit, " ").param("version", "" + current.getVersion()), 422))
                .contains("This value is required.", "action=\"" + BASE + edit + "\"");
        assertThat(page(post(BASE + edit).with(ADMIN).with(csrf()).param("texts[en]", TEXT)
                .param("startDate", "tomorrow").param("version", "" + current.getVersion()), 422))
                .contains("The date is not valid.");
        assertThat(query.findCurrent().orElseThrow().getTexts()).containsEntry("en", TEXT);
    }

    @Test
    void aChangeOfAnotherAdministratorInTheMeantimeWins() throws Exception {
        SystemInformation current = publish(TEXT);
        command.edit(current.getId(), current.getVersion(),
                new SystemInformationDraft(Map.of("en", "SYN-SI other admin"), null, null), CORE);
        MockHttpSession session = new MockHttpSession();
        String detail = BASE + "/" + current.getId();

        mvc.perform(form("/" + current.getId() + "/edit", "SYN-SI too late").session(session)
                .param("version", "" + current.getVersion())).andExpect(redirectedUrl(detail));

        assertThat(page(get(detail).with(ADMIN).session(session), 200)).contains("Somebody changed the system information",
                "SYN-SI other admin").doesNotContain("SYN-SI too late");
    }

    @Test
    void theHistoryListsTheOldMessagesWithAPager() throws Exception {
        assertThat(main(page(get(BASE + "/history").with(ADMIN), 200))).contains("There are no old messages.")
                .doesNotContain("pagination");
        for (int number = 0; number <= PageSize.HISTORY.limit() + 1; number++) {
            publish("SYN-SI message " + number);
        }

        String first = main(page(get(BASE + "/history").param("page", "0").with(ADMIN), 200));
        assertThat(first.split("<tr>", -1)).hasSize(PageSize.HISTORY.limit() + 2);
        assertThat(first).contains("Page 1 of 2", "href=\"" + BASE + "/history?page=2\"", "aria-label=\"Next\"");
        String second = main(page(get(BASE + "/history").param("page", "2").with(ADMIN), 200));
        assertThat(second.split("<tr>", -1)).hasSize(3);
        assertThat(second).contains("Page 2 of 2", "href=\"" + BASE + "/history?page=1\"");
    }

    @Test
    void theHistoryOffersThePageSizesAndKeepsTheChoiceInTheSession() throws Exception {
        assertThat(main(page(get(BASE + "/history").with(ADMIN), 200))).doesNotContain("page-size");
        for (int number = 0; number <= PageSize.HISTORY.limit() + 1; number++) {
            mvc.perform(form("/new", TEXT + number));
        }
        MockHttpSession session = new MockHttpSession();

        String html = page(get(BASE + "/history").param("size", "50").with(ADMIN).session(session), 200);

        assertThat(html).contains("<option value=\"50\" selected>", "<option value=\"all\">All</option>", "Page 1 of 1",
                "action=\"" + BASE + "/history\"", BASE + "/history?size=50&amp;page=1&amp;lang=de\"");
        assertThat(main(html).split("<tr>", -1)).hasSize(PageSize.HISTORY.limit() + 3);
        assertThat(session.getAttribute(PageSize.SESSION_ATTRIBUTE)).isEqualTo("50");
        assertThat(main(page(get(BASE + "/history").with(ADMIN).session(session), 200)))
                .contains("<option value=\"50\" selected>");
        assertThat(main(page(get(BASE + "/history").param("size", "10").param("page", "2").with(ADMIN), 200)))
                .contains("Page 2 of 2", "href=\"" + BASE + "/history?size=10&amp;page=1\"");
    }
}
