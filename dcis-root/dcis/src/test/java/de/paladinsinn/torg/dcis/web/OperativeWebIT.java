/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.dcis.TestSsoRegistration;
import de.paladinsinn.torg.dcis.TestUserProfiles.TestUser;
import de.paladinsinn.torg.dcis.TestUserProfiles;
import de.paladinsinn.torg.dcis.TestcontainersConfiguration;
import de.paladinsinn.torg.dcis.application.port.in.HistoryCommand;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The server rendered UI (ADR-020, ADR-021, ADR-043, ADR-044): public read-only pages, the faction (tenant) of the
 * session or of the operative, language switch, and the signed in forms with CSRF protection.
 */
@SpringBootTest
@Import({TestcontainersConfiguration.class, TestSsoRegistration.class})
class OperativeWebIT {
    private static final String LIST = "/operative";
    private static final String OPERATIVE = LIST + "/";
    private static final String HOME = "delphi-council";
    private static final byte[] PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR4nGP4z8DwHwAFAAH/iZk9HQAAAABJRU5ErkJggg==");
    private static final Pattern IMAGE_SRC = Pattern.compile("src=\"(/images/[0-9a-f-]{36})\"");

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private OperativeCommand command;
    @Autowired
    private OperativeQuery query;
    @Autowired
    private HistoryCommand historyCommand;
    @Autowired
    private HistoryPersistencePort historyPersistence;
    @Autowired
    private UserProfileLogin profileLogin;

    private MockMvc mvc;
    private String alice;
    private String bob;
    private String orga;
    private String judge;
    private TestUserProfiles.Users users;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        String run = UUID.randomUUID().toString().substring(0, 8);
        alice = "alice" + run;
        bob = "bob" + run;
        orga = "orga" + run;
        judge = "judge" + run;
        users = new TestUserProfiles.Users(profileLogin);
    }

    /** The synthetic user with a stored user profile; ownership follows the id of the profile (ADR-056). */
    private TestUser user(final String name) {
        return users.get(name);
    }

    private RequestPostProcessor login(final String name, final String... roles) {
        return user(name).login(roles);
    }

    private OperativeCaller caller(final String name, final String... roles) {
        return user(name).caller(roles);
    }

    private static String uniqueName() {
        return "Op-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private Operative persist(final String owner, final String name) {
        return command.save("delphi-council", query.newOperative("delphi-council", user(owner).profileId())
                .toBuilder().name(name).occupation("Realm Runner").description("Experienced field operator").build(),
                caller(owner, "PLAYER"));
    }

    private Operative persistWithNotes(final String owner, final String name) {
        Operative saved = persist(owner, name);
        return command.save("delphi-council", saved.toBuilder().notes("secret-notes").xp(60).build(),
                new OperativeCaller("orga", Set.of("ORGA")));
    }

    private static String idOf(final MockHttpServletResponse response) {
        return response.getRedirectedUrl().substring(response.getRedirectedUrl().lastIndexOf('/') + 1);
    }

    @Test
    void anonymousVisitorsReadTheListWithoutASession() throws Exception {
        String name = uniqueName();
        Operative operative = persistWithNotes(alice, name);

        MvcResult result = mvc.perform(get(LIST).queryParam("q", name))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_LANGUAGE, "en-GB"))
                .andExpect(header().stringValues(HttpHeaders.VARY, org.hamcrest.Matchers.hasItem("HX-Request")))
                .andExpect(content().string(containsString("<html lang=\"en-GB\">")))
                .andExpect(content().string(containsString(name)))
                .andExpect(content().string(containsString("href=\"" + OPERATIVE + operative.getId() + "\"")))
                .andExpect(content().string(containsString("Core Earth")))
                .andExpect(content().string(containsString("β - Beta")))
                .andExpect(content().string(containsString("Realm Runner")))
                .andExpect(content().string(containsString("Log in")))
                .andExpect(content().string(containsString("/oauth2/authorization/sso")))
                .andExpect(content().string(not(containsString("Register New Operative"))))
                .andExpect(content().string(not(containsString("secret-notes"))))
                .andExpect(content().string(not(containsString("name=\"_csrf\""))))
                .andReturn();

        assertThat(result.getRequest().getSession(false)).isNull();
    }

    @Test
    void theListIsAlsoServedWithoutTrailingSlashAndAsHtmxFragment() throws Exception {
        String name = uniqueName();
        persist(alice, name);

        mvc.perform(get(LIST).queryParam("q", name)).andExpect(status().isOk())
                .andExpect(content().string(containsString("<html")));

        mvc.perform(get(OPERATIVE).queryParam("q", name).header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(header().stringValues(HttpHeaders.VARY, org.hamcrest.Matchers.hasItem("HX-Request")))
                .andExpect(content().string(containsString("id=\"dcis-results\"")))
                .andExpect(content().string(containsString(name)))
                .andExpect(content().string(not(containsString("<html"))));

        mvc.perform(get(LIST).queryParam("q", "nobody-" + UUID.randomUUID()).queryParam("clearance", "unknown"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("No operatives found.")));
    }

    @Test
    void aHistoryRestoreOfHtmxGetsTheFullListPage() throws Exception {
        String name = uniqueName();
        persist(alice, name);

        // Back and forward: htmx loads the pushed URL again and swaps the answer into the whole body.
        mvc.perform(get(LIST).queryParam("q", name).header("HX-Request", "true")
                        .header("HX-History-Restore-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(header().stringValues(HttpHeaders.VARY,
                        org.hamcrest.Matchers.hasItems("HX-Request", "HX-History-Restore-Request")))
                .andExpect(content().string(containsString("<html")))
                .andExpect(content().string(containsString(name)));
    }

    @Test
    void theListIsPagedAndKeepsTheFilter() throws Exception {
        String prefix = "Page" + UUID.randomUUID().toString().substring(0, 6);
        for (int i = 0; i < 13; i++) {
            persist(alice, prefix + "-" + i);
        }

        mvc.perform(get(LIST).queryParam("q", prefix).queryParam("cosm", "core-earth")
                        .queryParam("clearance", "alpha").queryParam("includeDeleted", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Page 1 of 2")))
                .andExpect(content().string(containsString("13 operatives found")))
                .andExpect(content().string(containsString("q=" + prefix + "&amp;cosm=core-earth&amp;clearance=alpha"
                        + "&amp;includeDeleted=true&amp;page=2")));
        mvc.perform(get(LIST).queryParam("q", prefix).queryParam("page", "2"))
                .andExpect(content().string(containsString("Page 2 of 2")))
                .andExpect(content().string(containsString("q=" + prefix + "&amp;page=1")));
        // a page before the first one is the first one
        mvc.perform(get(LIST).queryParam("q", prefix).queryParam("page", "-4"))
                .andExpect(content().string(containsString("Page 1 of 2")));
    }

    @Test
    void anonymousVisitorsReadTheDetailsWithoutPlayerNotesAndEditControls() throws Exception {
        Operative operative = persistWithNotes(alice, uniqueName());

        MvcResult result = mvc.perform(get(OPERATIVE + operative.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(operative.getName())))
                .andExpect(content().string(containsString("Experienced field operator")))
                .andExpect(content().string(containsString("60 (β - Beta)")))
                .andExpect(content().string(containsString("Active")))
                .andExpect(content().string(containsString("Last modified")))
                // no value is shown as a dash and never as an empty cell
                .andExpect(content().string(not(containsString("<dd class=\"col-sm-8\"></dd>"))))
                .andExpect(content().string(not(containsString("secret-notes"))))
                .andExpect(content().string(not(containsString(alice))))
                .andExpect(content().string(not(containsString("/edit"))))
                .andExpect(content().string(not(containsString("Edit"))))
                .andExpect(content().string(not(containsString("Money"))))
                .andExpect(content().string(not(containsString("<dt class=\"col-sm-4\">Faction"))))
                .andReturn();

        assertThat(result.getRequest().getSession(false)).isNull();
    }

    @Test
    void ownersSeeThePlayerAndTheEditLinkOrgaAlsoTheNotes() throws Exception {
        Operative operative = persistWithNotes(alice, uniqueName());
        String url = OPERATIVE + operative.getId();

        mvc.perform(get(url).with(login(alice, "PLAYER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"" + url + "/edit\"")))
                .andExpect(content().string(containsString(alice)))
                .andExpect(content().string(containsString("href=\"/briefings\"")))
                .andExpect(content().string(containsString("Log out")))
                .andExpect(content().string(containsString("name=\"_csrf\"")))
                .andExpect(content().string(not(containsString("secret-notes"))));
        mvc.perform(get(url).with(login(bob, "PLAYER")))
                .andExpect(content().string(not(containsString("/edit"))))
                .andExpect(content().string(not(containsString(alice))));
        mvc.perform(get(url).with(login(orga, "ORGA")))
                .andExpect(content().string(containsString("/edit")))
                .andExpect(content().string(containsString(alice)))
                .andExpect(content().string(containsString("Internal notes")))
                .andExpect(content().string(containsString("secret-notes")));
    }

    @Test
    void portraitsAreRenderedWithoutReferrer() throws Exception {
        Operative operative = persist(alice, uniqueName());
        command.save("delphi-council", operative.toBuilder().portraitUrl("https://example.org/jane.png").build(),
                caller(alice, "PLAYER"));

        mvc.perform(get(OPERATIVE + operative.getId()))
                .andExpect(content().string(containsString("src=\"https://example.org/jane.png\"")))
                .andExpect(content().string(containsString("referrerpolicy=\"no-referrer\"")));
        mvc.perform(get(LIST).queryParam("q", operative.getName()))
                .andExpect(content().string(containsString("src=\"https://example.org/jane.png\"")));
    }

    @Test
    void theLanguageIsSwitchedWithAParameterAndRemembered() throws Exception {
        Operative retired = persist(alice, uniqueName());
        retired = command.retire("delphi-council", retired.getId(), caller(alice, "PLAYER"));
        String url = OPERATIVE + retired.getId();

        mvc.perform(get(url).queryParam("lang", "de"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_LANGUAGE, "de"))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("TORG_LANG=de")))
                .andExpect(content().string(containsString("<html lang=\"de\">")))
                .andExpect(content().string(containsString("Ausgeschieden")))
                .andExpect(content().string(containsString("Kernerde")))
                .andExpect(content().string(containsString("Details des Agenten")))
                .andExpect(content().string(containsString("Anmelden")));
        mvc.perform(get(url).header("Accept-Language", "fr"))
                .andExpect(content().string(containsString("Terre Noyau")))
                .andExpect(content().string(containsString("Retraité")));
        mvc.perform(get(url).cookie(new jakarta.servlet.http.Cookie("TORG_LANG", "es-ES")))
                .andExpect(content().string(containsString("Tierra Núcleo")))
                .andExpect(content().string(containsString("Retirado")));
        mvc.perform(get(url).queryParam("lang", "xx"))
                .andExpect(content().string(containsString("Core Earth")));
        mvc.perform(get(LIST).queryParam("lang", "de").queryParam("q", "abc"))
                // The language bar is a bar of plain links (frame of to-do 34): each flag keeps the query of the page.
                .andExpect(content().string(org.hamcrest.Matchers.matchesRegex(
                        "(?s).*class=\"dcis-language-flag[^\"]*\" href=\"[^\"]*[?&;]q=abc[&\"].*")));
    }

    @Test
    void theFactionSwitchLeadsToTheOtherTenant() throws Exception {
        // the root is the home page; the faction switch starts from any page
        mvc.perform(get("/")).andExpect(status().isOk());
        MockHttpSession session = new MockHttpSession();
        mvc.perform(post("/faction").session(session).with(login(alice, "PLAYER")).with(csrf())
                        .param("faction", "other-faction"))
                .andExpect(status().isSeeOther()).andExpect(redirectedUrl(LIST));
        mvc.perform(post("/faction").session(session).with(login(alice, "PLAYER")).with(csrf())
                        .param("faction", "nobody"))
                .andExpect(Notices.notFound());

        mvc.perform(get(LIST).session(session).with(login(alice, "PLAYER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<option value=\"other-faction\" selected>Other Faction")));
        mvc.perform(get(OPERATIVE + "new").session(session).with(login(alice, "PLAYER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<option value=\"other-faction\" selected>Other Faction")));
    }

    @Test
    void operativesOfOtherFactionsAreNotFound() throws Exception {
        Operative operative = persist(alice, uniqueName());

        mvc.perform(get(OPERATIVE + operative.getId()).queryParam("faction", "other-faction"))
                .andExpect(Notices.notFound());
        mvc.perform(get(OPERATIVE + UUID.randomUUID())).andExpect(Notices.notFound());
        mvc.perform(get(OPERATIVE + operative.getId() + "/edit").queryParam("faction", "other-faction")
                        .with(login(alice, "PLAYER")))
                .andExpect(Notices.notFound());
    }

    @Test
    void theCosmIsShownAsBadgeInTheListAndTheDetails() throws Exception {
        String name = uniqueName();
        Operative operative = persist(alice, name);
        String badge = "<span class=\"badge badge-cosm badge-cosm-core-earth\">Core Earth</span>";

        mvc.perform(get(LIST).queryParam("q", name))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(badge)));
        mvc.perform(get(OPERATIVE + operative.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(badge)));
    }

    @Test
    void staticResourcesArePublic() throws Exception {
        mvc.perform(get("/themes/dcis/dcis.css")).andExpect(status().isOk());
        mvc.perform(get("/themes/dcis/icons/cosm_core_earth.webp")).andExpect(status().isOk());
        mvc.perform(get("/themes/dcis/icons/cosm_tharkold.webp")).andExpect(status().isOk());
        mvc.perform(get("/torg/js/csrf.js")).andExpect(status().isOk());
        mvc.perform(get("/js/dcis.js")).andExpect(status().isOk());
        mvc.perform(get("/webjars/bootstrap/dist/css/bootstrap.min.css")).andExpect(status().isOk());
    }

    @Test
    void theLayoutLoadsThePublicAssetsOfTheSearchableSelects() throws Exception {
        String js = "/webjars/tom-select/dist/js/tom-select.complete.min.js";
        String css = "/webjars/tom-select/dist/css/tom-select.bootstrap5.min.css";
        String script = "/torg/js/searchable-selects.js";

        mvc.perform(get(LIST))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<script src=\"" + js + "\">")))
                .andExpect(content().string(containsString("<link rel=\"stylesheet\" href=\"" + css + "\">")))
                .andExpect(content().string(containsString("<script src=\"" + script + "\""
                        + " data-hint=\"Type to filter the list.\"")))
                .andExpect(content().string(containsString("data-results=\"Matching entries: {0}\"")))
                .andExpect(content().string(containsString("data-no-results=\"No matching entry\"")))
                .andExpect(content().string(containsString("data-remove=\"Remove {0}\"")));
        for (String asset : new String[] {js, css, script}) {
            mvc.perform(get(asset)).andExpect(status().isOk());
        }
    }

    @Test
    void writingNeedsALogin() throws Exception {
        Operative operative = persist(alice, uniqueName());

        for (String path : new String[] {OPERATIVE + "new", OPERATIVE + operative.getId() + "/edit"}) {
            mvc.perform(get(path)).andExpect(Notices.loginRequired());
        }
        for (String path : new String[] {OPERATIVE + "new", OPERATIVE + operative.getId() + "/edit",
                OPERATIVE + operative.getId() + "/retire", OPERATIVE + operative.getId() + "/pseudonymize"}) {
            mvc.perform(post(path).with(csrf())).andExpect(Notices.loginRequired());
        }
    }

    @Test
    void formsRejectRequestsWithoutCsrfToken() throws Exception {
        Operative operative = persist(alice, uniqueName());

        mvc.perform(post(OPERATIVE + "new").with(login(alice, "PLAYER")).param("name", "No-Csrf"))
                .andExpect(status().isForbidden());
        mvc.perform(post(OPERATIVE + operative.getId() + "/pseudonymize").with(login(alice, "PLAYER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void playersRegisterANewOperative() throws Exception {
        String name = uniqueName();

        mvc.perform(get(OPERATIVE + "new").with(login(alice, "PLAYER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"_csrf\"")))
                .andExpect(content().string(containsString("enctype=\"multipart/form-data\"")))
                .andExpect(content().string(containsString("<option value=\"core-earth\" selected>Core Earth")))
                .andExpect(content().string(containsString("disabled")))
                .andExpect(content().string(not(containsString("name=\"notes\""))))
                .andExpect(content().string(not(containsString("name=\"xp\""))));

        MockHttpServletResponse response = mvc.perform(post(OPERATIVE + "new").with(login(alice, "PLAYER")).with(csrf()).param("faction", HOME)
                        .param("name", name).param("cosm", "tharkold").param("occupation", "Pilot")
                        .param("description", "Hello").param("portraitUrl", "https://example.org/a.png")
                        .param("xp", "999").param("notes", "sneaky"))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrlPattern(OPERATIVE + "*")).andReturn().getResponse();

        Operative saved = query.findById("delphi-council", UUID.fromString(idOf(response))).orElseThrow();
        assertThat(saved.getOwner()).isEqualTo(user(alice).profileId());
        assertThat(saved.getCosm()).isEqualTo("tharkold");
        assertThat(saved.getXp()).isZero();
        assertThat(saved.getNotes()).isNull();
        assertThat(saved.getPortraitUrl()).isEqualTo("https://example.org/a.png");
        mvc.perform(get(response.getRedirectedUrl())).andExpect(content().string(containsString("Tharkold")));
    }

    @Test
    void invalidInputIsShownAgainInTheForm() throws Exception {
        mvc.perform(post(OPERATIVE + "new").with(login(alice, "PLAYER")).with(csrf()).param("faction", HOME)
                        .param("name", "x").param("cosm", "atlantis").param("occupation", "Pilot")
                        .param("portraitUrl", "ftp://example.org/a.png"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("Name must be between 3 and 100 characters long.")))
                .andExpect(content().string(containsString("Cosm is not a known cosm.")))
                .andExpect(content().string(containsString("Portrait must be an uploaded image or an https URL.")))
                .andExpect(content().string(containsString("value=\"x\"")))
                .andExpect(content().string(containsString("value=\"Pilot\"")));
        mvc.perform(post(OPERATIVE + "new").with(login(alice, "PLAYER")).with(csrf()).param("faction", HOME).param("lang", "de")
                        .param("name", "x"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("Name muss zwischen 3 und 100 Zeichen lang sein.")));
        mvc.perform(post(OPERATIVE + "new").with(login(alice, "PLAYER")).with(csrf()).param("faction", HOME))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("Name is required.")));
    }

    @Test
    void aNameOfTheSameOwnerIsShownAsErrorAtTheNameFieldOfTheCreateForm() throws Exception {
        String name = uniqueName();
        persist(alice, name);

        mvc.perform(post(OPERATIVE + "new").with(login(alice, "PLAYER")).with(csrf()).param("faction", HOME)
                        .param("name", name).param("cosm", "tharkold").param("occupation", "Pilot"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("class=\"form-control is-invalid\" id=\"f-name\"")))
                .andExpect(content().string(containsString("aria-invalid=\"true\"")))
                .andExpect(content().string(containsString("aria-describedby=\"f-name-error\"")))
                .andExpect(content().string(containsString(
                        "<div class=\"invalid-feedback\" id=\"f-name-error\">Name: another operative of the same player"
                                + " already has this name.</div>")))
                .andExpect(content().string(containsString("value=\"" + name + "\"")))
                .andExpect(content().string(containsString("value=\"Pilot\"")));
        mvc.perform(post(OPERATIVE + "new").with(login(alice, "PLAYER")).with(csrf()).param("faction", HOME)
                        .param("lang", "de").param("name", name))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("Ein anderer Agent desselben Spielers")));
        mvc.perform(get(OPERATIVE + "new").with(login(alice, "PLAYER")))
                .andExpect(content().string(not(containsString("aria-invalid"))))
                .andExpect(content().string(not(containsString("f-name-error"))));
    }

    @Test
    void aNameOfAnotherOwnerIsAllowedAndAnUnchangedNameIsNoConflict() throws Exception {
        String name = uniqueName();
        persist(alice, name);

        MockHttpServletResponse other = mvc.perform(post(OPERATIVE + "new").with(login(bob, "PLAYER")).with(csrf())
                        .param("faction", HOME).param("name", name).param("cosm", "tharkold"))
                .andExpect(status().isSeeOther()).andReturn().getResponse();
        mvc.perform(post(other.getRedirectedUrl() + "/edit").with(login(bob, "PLAYER")).with(csrf())
                        .param("name", name).param("occupation", "Pilot"))
                .andExpect(status().isSeeOther());
    }

    @Test
    void aNameOfTheSameOwnerIsShownAsErrorAtTheNameFieldOfTheEditForm() throws Exception {
        String name = uniqueName();
        persist(alice, name);
        Operative second = persist(alice, uniqueName());

        mvc.perform(post(OPERATIVE + second.getId() + "/edit").with(login(alice, "PLAYER")).with(csrf())
                        .param("name", name).param("occupation", "Pilot"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("aria-describedby=\"f-name-error\"")))
                .andExpect(content().string(containsString("already has this name.</div>")))
                .andExpect(content().string(containsString("value=\"" + name + "\"")));
        assertThat(query.findById("delphi-council", second.getId()).orElseThrow().getName())
                .isEqualTo(second.getName());
    }

    @Test
    void portraitsCanBeUploadedAndAreRemovedWhenReplaced() throws Exception {
        MockMultipartFile file = new MockMultipartFile("portraitFile", "portrait.png", "image/png", PNG);

        MockHttpServletResponse created = mvc.perform(multipart(OPERATIVE + "new").file(file)
                        .with(login(alice, "PLAYER")).with(csrf()).param("faction", HOME).param("name", uniqueName())
                        .param("portraitUrl", "https://example.org/ignored.png"))
                .andExpect(status().isSeeOther()).andReturn().getResponse();
        String detail = mvc.perform(get(created.getRedirectedUrl())).andExpect(status().isOk()).andReturn()
                .getResponse().getContentAsString();
        Matcher image = IMAGE_SRC.matcher(detail);
        assertThat(image.find()).isTrue();
        String imageUrl = image.group(1);
        mvc.perform(get(imageUrl)).andExpect(status().isOk()).andExpect(header().string("X-Content-Type-Options", "nosniff"));

        mvc.perform(post(created.getRedirectedUrl() + "/edit").with(login(alice, "PLAYER")).with(csrf())
                        .param("name", uniqueName()).param("portraitUrl", "https://example.org/b.png"))
                .andExpect(status().isSeeOther());

        mvc.perform(get(imageUrl)).andExpect(status().isNotFound());
    }

    @Test
    void invalidUploadsAreReportedInTheForm() throws Exception {
        MockMultipartFile notAnImage = new MockMultipartFile("portraitFile", "x.png", "image/png",
                "plain text".getBytes(StandardCharsets.UTF_8));
        String name = uniqueName();

        mvc.perform(multipart(OPERATIVE + "new").file(notAnImage).with(login(alice, "PLAYER")).with(csrf()).param("faction", HOME)
                        .param("name", name))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("not a valid PNG, JPEG, or WebP image")))
                .andExpect(content().string(containsString("value=\"" + name + "\"")));
        // an image that is stored, but then the data is rejected, leaves no image behind
        MockMultipartFile file = new MockMultipartFile("portraitFile", "portrait.png", "image/png", PNG);
        mvc.perform(multipart(OPERATIVE + "new").file(file).with(login(alice, "PLAYER")).with(csrf()).param("faction", HOME).param("name", "x"))
                .andExpect(status().isUnprocessableContent());
        // an empty file field is no upload
        mvc.perform(multipart(OPERATIVE + "new")
                        .file(new MockMultipartFile("portraitFile", "", "application/octet-stream", new byte[0]))
                        .with(login(alice, "PLAYER")).with(csrf()).param("faction", HOME).param("name", uniqueName()))
                .andExpect(status().isSeeOther());
    }

    @Test
    void ownersEditTheirProfileButOnlyOrgaChangesXpAndNotes() throws Exception {
        Operative operative = persistWithNotes(alice, uniqueName());
        String url = OPERATIVE + operative.getId();

        mvc.perform(get(url + "/edit").with(login(alice, "PLAYER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"" + operative.getName() + "\"")))
                .andExpect(content().string(not(containsString("secret-notes"))))
                .andExpect(content().string(not(containsString("name=\"xp\""))));
        mvc.perform(get(url).with(login(alice, "PLAYER")))
                .andExpect(content().string(containsString("Pseudonymize")));
        mvc.perform(post(url + "/edit").with(login(alice, "PLAYER")).with(csrf())
                        .param("name", "Renamed-" + UUID.randomUUID().toString().substring(0, 6))
                        .param("description", "New text").param("xp", "5000").param("notes", "mine"))
                .andExpect(status().isSeeOther()).andExpect(redirectedUrl(url));
        assertThat(query.findById("delphi-council", operative.getId()).orElseThrow().getXp()).isEqualTo(60);

        mvc.perform(get(url + "/edit").with(login(orga, "ORGA")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"xp\"")))
                .andExpect(content().string(containsString("secret-notes")));
        mvc.perform(post(url + "/edit").with(login(orga, "ORGA")).with(csrf())
                        .param("name", operative.getName()).param("xp", "250").param("notes", "new notes"))
                .andExpect(status().isSeeOther());
        Operative changed = query.findById("delphi-council", operative.getId()).orElseThrow();
        assertThat(changed.getXp()).isEqualTo(250);
        assertThat(changed.getNotes()).isEqualTo("new notes");
        mvc.perform(get(url).with(login(orga, "ORGA")))
                .andExpect(content().string(containsString("250 (γ - Gamma)")));
    }

    @Test
    void invalidXpIsReported() throws Exception {
        Operative operative = persist(alice, uniqueName());

        for (String xp : new String[] {"many", "-5"}) {
            mvc.perform(post(OPERATIVE + operative.getId() + "/edit").with(login(orga, "ORGA")).with(csrf())
                            .param("name", operative.getName()).param("xp", xp))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(content().string(containsString("The XP must be a whole number of zero or more.")));
        }
        mvc.perform(post(OPERATIVE + operative.getId() + "/edit").with(login(orga, "ORGA")).with(csrf())
                        .param("name", operative.getName()).param("xp", " "))
                .andExpect(status().isSeeOther());
    }

    @Test
    void otherPlayersMayNotEdit() throws Exception {
        Operative operative = persist(alice, uniqueName());
        String url = OPERATIVE + operative.getId();

        mvc.perform(get(url + "/edit").with(login(bob, "PLAYER")))
                .andExpect(status().isForbidden())
                .andExpect(content().string(containsString("Access denied")));
        mvc.perform(post(url + "/edit").with(login(bob, "PLAYER")).with(csrf()).param("name", "Hijacked"))
                .andExpect(status().isForbidden());
        mvc.perform(post(url + "/retire").with(login(bob, "PLAYER")).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(post(url + "/pseudonymize").with(login(bob, "PLAYER")).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(post(OPERATIVE + UUID.randomUUID() + "/edit").with(login(bob, "PLAYER")).with(csrf())
                        .param("name", "Ghost-Writer"))
                .andExpect(Notices.notFound());
        mvc.perform(post(OPERATIVE + UUID.randomUUID() + "/retire").with(login(bob, "PLAYER")).with(csrf()))
                .andExpect(Notices.notFound());
        mvc.perform(post(OPERATIVE + UUID.randomUUID() + "/pseudonymize").param("faction", "nobody")
                        .with(login(bob, "PLAYER")).with(csrf()))
                .andExpect(Notices.notFound());
    }

    @Test
    void ownersRetireAndPseudonymizeTheirOperative() throws Exception {
        Operative retired = persist(alice, uniqueName());
        Operative pseudonymized = persist(alice, uniqueName());

        mvc.perform(post(OPERATIVE + retired.getId() + "/retire").with(login(alice, "PLAYER")).with(csrf()))
                .andExpect(status().isSeeOther()).andExpect(redirectedUrl(OPERATIVE + retired.getId()));
        mvc.perform(get(OPERATIVE + retired.getId())).andExpect(content().string(containsString("Retired")));
        mvc.perform(get(OPERATIVE + retired.getId() + "/edit").with(login(alice, "PLAYER")))
                .andExpect(content().string(not(containsString("dcis-retire-modal"))));

        mvc.perform(get(OPERATIVE + pseudonymized.getId() + "/edit").with(login(alice, "PLAYER")))
                .andExpect(content().string(not(containsString("dcis-pseudonymize-modal"))))
                .andExpect(content().string(containsString("dcis-retire-modal")));
        mvc.perform(get(OPERATIVE + pseudonymized.getId()).with(login(alice, "PLAYER")))
                .andExpect(content().string(containsString("dcis-pseudonymize-modal")));
        mvc.perform(post(OPERATIVE + pseudonymized.getId() + "/pseudonymize").with(login(alice, "PLAYER")).with(csrf()))
                .andExpect(status().isSeeOther());
        mvc.perform(get(OPERATIVE + pseudonymized.getId()).with(login(orga, "ORGA")))
                .andExpect(content().string(containsString("pseudonym-" + pseudonymized.getId().toString()
                        .replace("-", ""))))
                .andExpect(content().string(containsString(alice)));
        // The owner finds the own deleted operative and may reactivate it; nobody else learns whose it was.
        mvc.perform(get(OPERATIVE + pseudonymized.getId()).with(login(alice, "PLAYER")))
                .andExpect(content().string(containsString("Retired")))
                .andExpect(content().string(containsString("/reactivate\"")));
        for (RequestPostProcessor other : List.of(login(bob, "PLAYER"), login(bob, "COMMANDER"),
                org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                        .anonymous())) {
            mvc.perform(get(OPERATIVE + pseudonymized.getId()).with(other))
                    .andExpect(content().string(containsString("pseudonym-")))
                    .andExpect(content().string(not(containsString(alice))))
                    .andExpect(content().string(not(containsString("/reactivate\""))));
        }
    }

    @Test
    void ownersJudgesAndAdminsReactivateARetiredOperative() throws Exception {
        Operative operative = command.retire(HOME, persist(alice, uniqueName()).getId(), caller(alice, "PLAYER"));
        String url = OPERATIVE + operative.getId();
        String action = "action=\"" + url + "/reactivate\"";

        // Only who may reactivate sees the button.
        mvc.perform(get(url)).andExpect(content().string(not(containsString(action))));
        mvc.perform(get(url).with(login(bob, "PLAYER"))).andExpect(content().string(not(containsString(action))));
        mvc.perform(get(url).with(login(orga, "ORGA"))).andExpect(content().string(not(containsString(action))));
        mvc.perform(get(url).with(login(alice, "PLAYER")))
                .andExpect(content().string(containsString(action)))
                .andExpect(content().string(containsString("Reactivate")));

        mvc.perform(post(url + "/reactivate").with(login(alice, "PLAYER")).with(csrf()))
                .andExpect(status().isSeeOther()).andExpect(redirectedUrl(url));
        assertThat(query.findById(operative.getId()).orElseThrow().isRetired()).isFalse();
        // An active operative offers no reactivation.
        mvc.perform(get(url).with(login(alice, "PLAYER")))
                .andExpect(content().string(containsString("Active")))
                .andExpect(content().string(not(containsString(action))));

        for (String role : new String[] {"JUDGE", "ADMIN"}) {
            command.retire(HOME, operative.getId(), caller(alice, "PLAYER"));
            mvc.perform(get(url).with(login(judge, role))).andExpect(content().string(containsString(action)));
            mvc.perform(post(url + "/reactivate").with(login(judge, role)).with(csrf()))
                    .andExpect(status().isSeeOther()).andExpect(redirectedUrl(url));
            assertThat(query.findById(operative.getId()).orElseThrow().isRetired()).isFalse();
        }
    }

    @Test
    void theReactivationIsDeniedToOthersAndReportsMissingOperatives() throws Exception {
        Operative operative = command.retire(HOME, persist(alice, uniqueName()).getId(), caller(alice, "PLAYER"));
        String url = OPERATIVE + operative.getId();

        mvc.perform(post(url + "/reactivate").with(csrf())).andExpect(Notices.loginRequired());
        mvc.perform(post(url + "/reactivate").with(login(alice, "PLAYER"))).andExpect(status().isForbidden());
        for (RequestPostProcessor other : List.of(login(bob, "PLAYER"), login(orga, "ORGA"))) {
            mvc.perform(post(url + "/reactivate").with(other).with(csrf()))
                    .andExpect(status().isForbidden())
                    .andExpect(content().string(containsString("Access denied")));
        }
        assertThat(query.findById(operative.getId()).orElseThrow().isRetired()).isTrue();

        mvc.perform(post(OPERATIVE + UUID.randomUUID() + "/reactivate").with(login(alice, "PLAYER")).with(csrf()))
                .andExpect(Notices.notFound());
        mvc.perform(post(url + "/reactivate").param("faction", "other-faction").with(login(alice, "PLAYER"))
                        .with(csrf()))
                .andExpect(Notices.notFound());
    }

    @Test
    void ownersJudgesAndAdminsDeleteOnTheDetailPageButOrgaDoesNot() throws Exception {
        String button = "data-bs-target=\"#dcis-pseudonymize-modal\"";
        Operative byJudge = persist(alice, uniqueName());
        Operative byAdmin = persist(alice, uniqueName());

        mvc.perform(get(OPERATIVE + byJudge.getId())).andExpect(content().string(not(containsString(button))));
        mvc.perform(get(OPERATIVE + byJudge.getId()).with(login(orga, "ORGA")))
                .andExpect(content().string(not(containsString(button))));
        mvc.perform(post(OPERATIVE + byJudge.getId() + "/pseudonymize").with(login(orga, "ORGA")).with(csrf()))
                .andExpect(status().isForbidden());
        assertThat(query.findById(byJudge.getId()).orElseThrow().isPseudonymized()).isFalse();

        mvc.perform(get(OPERATIVE + byJudge.getId()).with(login(judge, "JUDGE")))
                .andExpect(content().string(containsString(button)))
                .andExpect(content().string(containsString(
                        "action=\"" + OPERATIVE + byJudge.getId() + "/pseudonymize\"")));
        mvc.perform(post(OPERATIVE + byJudge.getId() + "/pseudonymize").with(login(judge, "JUDGE")).with(csrf()))
                .andExpect(status().isSeeOther());
        mvc.perform(post(OPERATIVE + byAdmin.getId() + "/pseudonymize").with(login(judge, "ADMIN")).with(csrf()))
                .andExpect(status().isSeeOther());
        assertThat(query.findById(byJudge.getId()).orElseThrow().isPseudonymized()).isTrue();
        assertThat(query.findById(byAdmin.getId()).orElseThrow().isPseudonymized()).isTrue();
    }

    @Test
    void aFrozenOperativeAcceptsOnlyItsReactivationAndIsNormalAfterwards() throws Exception {
        Operative operative = command.pseudonymize(HOME, persist(alice, uniqueName()).getId(),
                caller(alice, "PLAYER"));
        String url = OPERATIVE + operative.getId();

        // Frozen: no edit or delete controls, only the reactivation for the owner, JUDGE, and ADMIN.
        mvc.perform(get(url).with(login(orga, "ORGA")))
                .andExpect(content().string(not(containsString("href=\"" + url + "/edit\""))))
                .andExpect(content().string(not(containsString("action=\"" + url + "/reactivate\""))));
        mvc.perform(get(url).with(login(judge, "ADMIN")))
                .andExpect(content().string(not(containsString("href=\"" + url + "/edit\""))))
                .andExpect(content().string(not(containsString("dcis-pseudonymize-modal"))))
                .andExpect(content().string(containsString("action=\"" + url + "/reactivate\"")));
        // Every other write is refused with the 409 page.
        mvc.perform(get(url + "/edit").with(login(orga, "ORGA")).queryParam("lang", "de"))
                .andExpect(status().isConflict())
                .andExpect(content().string(containsString("Agent pseudonymisiert")))
                .andExpect(content().string(containsString("Reaktivieren Sie ihn zuerst.")));
        mvc.perform(post(url + "/edit").with(login(orga, "ORGA")).with(csrf()).param("name", "Renamed-Again"))
                .andExpect(status().isConflict());
        mvc.perform(post(url + "/retire").with(login(orga, "ORGA")).with(csrf())).andExpect(status().isConflict());
        mvc.perform(post(url + "/pseudonymize").with(login(judge, "JUDGE")).with(csrf()))
                .andExpect(status().isConflict());
        assertThat(query.findById(operative.getId()).orElseThrow().getName()).isEqualTo(operative.getName());

        mvc.perform(post(url + "/reactivate").with(login(judge, "JUDGE")).with(csrf()))
                .andExpect(status().isSeeOther()).andExpect(redirectedUrl(url));
        Operative active = query.findById(operative.getId()).orElseThrow();
        assertThat(active.isRetired()).isFalse();
        assertThat(active.getOwner()).isEqualTo(operative.getOwner()).isNotNull();

        // Afterwards it is a normal operative of its owner: ORGA edits it under the normal rules.
        mvc.perform(get(url + "/edit").with(login(orga, "ORGA"))).andExpect(status().isOk());
        mvc.perform(post(url + "/edit").with(login(orga, "ORGA")).with(csrf())
                        .param("name", operative.getName()).param("occupation", "Pilot"))
                .andExpect(status().isSeeOther()).andExpect(redirectedUrl(url));
        assertThat(query.findById(operative.getId()).orElseThrow().getOccupation()).isEqualTo("Pilot");
    }

    @Test
    void signedInUsersLogOutWithAPost() throws Exception {
        mvc.perform(post("/logout").with(login(alice, "PLAYER")).with(csrf()))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/"));
        mvc.perform(post("/logout").with(login(alice, "PLAYER"))).andExpect(status().isForbidden());
    }

    @Test
    void theErrorPageIsLocalized() throws Exception {
        ResultActions result = mvc.perform(get(OPERATIVE + UUID.randomUUID()).queryParam("lang", "de"));

        // a missing operative leads to the home page, which names the reason in the language of the session
        result.andExpect(Notices.notFound());
        mvc.perform(get("/").queryParam("notice", "not-found").queryParam("lang", "de"))
                .andExpect(content().string(containsString("Die angefragte Seite gibt es nicht.")));
    }

    // ---- faction (tenant) of the session and of the operative, ADR-043 ----

    private Operative persistIn(final String faction, final String owner, final String name) {
        return command.save(faction, query.newOperative(faction, user(owner).profileId()).toBuilder().name(name)
                .build(), caller(owner, "PLAYER"));
    }

    private static String nameOf(final String prefix, final String faction) {
        return prefix + "-" + faction.substring(0, 5);
    }

    @Test
    void theListShowsOnlyTheFactionSelectedInTheSession() throws Exception {
        String prefix = "Tenant" + UUID.randomUUID().toString().substring(0, 6);
        persistIn("delphi-council", alice, nameOf(prefix, "delphi-council"));
        persistIn("other-faction", alice, nameOf(prefix, "other-faction"));
        MockHttpSession session = new MockHttpSession();

        String before = mvc.perform(get(LIST).session(session).with(login(alice, "PLAYER")).queryParam("q", prefix))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        mvc.perform(post("/faction").session(session).with(login(alice, "PLAYER")).with(csrf())
                .param("faction", "other-faction")).andExpect(status().isSeeOther());
        String after = mvc.perform(get(LIST).session(session).with(login(alice, "PLAYER")).queryParam("q", prefix)
                        .header("HX-Request", "true"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(before).contains(nameOf(prefix, "delphi-council")).doesNotContain(nameOf(prefix, "other-faction"))
                .contains("1 operatives found").doesNotContain("faction=");
        assertThat(after).contains(nameOf(prefix, "other-faction")).doesNotContain(nameOf(prefix, "delphi-council"))
                .doesNotContain("faction=");
        assertThat(before).isNotEqualTo(after);
    }

    @Test
    void aFactionOfTheSessionThatIsNotConfiguredFallsBackToTheDefault() throws Exception {
        String prefix = "Fallback" + UUID.randomUUID().toString().substring(0, 6);
        persistIn("delphi-council", alice, nameOf(prefix, "delphi-council"));
        persistIn("other-faction", alice, nameOf(prefix, "other-faction"));

        for (Object stored : new Object[] {"dissolved-faction", 42}) {
            MockHttpSession session = new MockHttpSession();
            session.setAttribute(FactionSelection.ATTRIBUTE, stored);
            mvc.perform(get(LIST).session(session).queryParam("q", prefix))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString(nameOf(prefix, "delphi-council"))))
                    .andExpect(content().string(not(containsString(nameOf(prefix, "other-faction")))));
        }
    }

    @Test
    void newOperativesBelongToTheChosenFaction() throws Exception {
        MockHttpSession session = new MockHttpSession();
        mvc.perform(post("/faction").session(session).with(login(alice, "PLAYER")).with(csrf())
                .param("faction", "other-faction")).andExpect(status().isSeeOther());

        // the form offers the factions and presets the Delphi Council, not the faction of the session (ADR-043)
        mvc.perform(get(OPERATIVE + "new").session(session).with(login(alice, "PLAYER")))
                .andExpect(content().string(containsString("id=\"f-faction\" name=\"faction\"")))
                .andExpect(content().string(containsString("<option value=\"other-faction\">Other Faction</option>")))
                .andExpect(content().string(containsString(
                        "<option value=\"" + HOME + "\" selected>Delphi Council</option>")));
        MockHttpServletResponse response = mvc.perform(post(OPERATIVE + "new").session(session)
                        .with(login(alice, "PLAYER")).with(csrf()).param("name", uniqueName())
                        .param("faction", "other-faction"))
                .andExpect(status().isSeeOther()).andExpect(redirectedUrlPattern(OPERATIVE + "*"))
                .andReturn().getResponse();

        UUID id = UUID.fromString(idOf(response));
        assertThat(query.findById(id).orElseThrow().getFaction()).isEqualTo("other-faction");
    }

    @Test
    void theFactionSelectionRejectsRequestsOfOtherSites() throws Exception {
        MockHttpSession session = new MockHttpSession();
        mvc.perform(post("/faction").session(session).param("faction", "other-faction"))
                .andExpect(status().isSeeOther());

        mvc.perform(post("/faction").session(session).param("faction", HOME).header("Sec-Fetch-Site", "cross-site"))
                .andExpect(status().isForbidden())
                .andExpect(content().string(containsString("Request rejected")));
        mvc.perform(post("/faction").session(session).param("faction", HOME)
                        .header(HttpHeaders.ORIGIN, "https://evil.example"))
                .andExpect(status().isForbidden());
        mvc.perform(get(LIST).session(session))
                .andExpect(content().string(containsString("<option value=\"other-faction\" selected>Other Faction")));

        for (String site : new String[] {"same-origin", "none"}) {
            mvc.perform(post("/faction").session(session).param("faction", HOME).header("Sec-Fetch-Site", site))
                    .andExpect(status().isSeeOther()).andExpect(redirectedUrl(LIST));
        }
        mvc.perform(post("/faction").session(session).param("faction", "other-faction")
                        .header(HttpHeaders.ORIGIN, "http://localhost").header("Sec-Fetch-Site", "same-origin"))
                .andExpect(status().isSeeOther());
        mvc.perform(get(LIST).session(session))
                .andExpect(content().string(containsString("<option value=\"other-faction\" selected>Other Faction")));
        mvc.perform(post("/faction").session(session).param("faction", HOME)).andExpect(status().isSeeOther());
        mvc.perform(get(LIST).session(session))
                .andExpect(content().string(containsString("<option value=\"delphi-council\" selected>Delphi Council")));
    }

    @Test
    void thePagesOfOneOperativeUseItsFaction() throws Exception {
        Operative operative = persistIn("other-faction", alice, uniqueName());
        String url = OPERATIVE + operative.getId();

        // the session (default faction) does not matter, the operative decides
        mvc.perform(get(url).with(login(alice, "PLAYER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(operative.getName())))
                .andExpect(content().string(containsString("<option value=\"other-faction\" selected>Other Faction")));
        mvc.perform(get(url)).andExpect(status().isOk())
                .andExpect(content().string(containsString("Other Faction")));
        mvc.perform(get(url).queryParam("faction", "other-faction")).andExpect(status().isOk());
        mvc.perform(get(url + "/edit").with(login(alice, "PLAYER"))).andExpect(status().isOk())
                .andExpect(content().string(containsString("action=\"" + url + "/edit\"")));

        // a request naming another faction looks like one for a missing operative
        for (String faction : new String[] {"delphi-council", "nobody"}) {
            mvc.perform(get(url).queryParam("faction", faction)).andExpect(Notices.notFound());
            mvc.perform(post(url + "/edit").param("faction", faction).with(login(alice, "PLAYER")).with(csrf())
                    .param("name", "Moved-Away")).andExpect(Notices.notFound());
            mvc.perform(post(url + "/retire").param("faction", faction).with(login(alice, "PLAYER")).with(csrf()))
                    .andExpect(Notices.notFound());
            mvc.perform(post(url + "/pseudonymize").param("faction", faction).with(login(alice, "PLAYER"))
                    .with(csrf())).andExpect(Notices.notFound());
        }
        assertThat(query.findById(operative.getId()).orElseThrow())
                .extracting(Operative::getName, Operative::isRetired).containsExactly(operative.getName(), false);

        mvc.perform(post(url + "/retire").param("faction", "other-faction").with(login(alice, "PLAYER")).with(csrf()))
                .andExpect(status().isSeeOther()).andExpect(redirectedUrl(url));
        assertThat(query.findById(operative.getId()).orElseThrow().isRetired()).isTrue();
    }

    @Test
    void anonymousVisitorsSeeAndSwitchTheFactionWithoutASessionOnMereViewing() throws Exception {
        String prefix = "Anon" + UUID.randomUUID().toString().substring(0, 6);
        persistIn("delphi-council", alice, nameOf(prefix, "delphi-council"));
        persistIn("other-faction", alice, nameOf(prefix, "other-faction"));

        MvcResult viewing = mvc.perform(get(LIST).queryParam("q", prefix))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<form method=\"post\" action=\"/faction\"")))
                .andExpect(content().string(containsString("<option value=\"delphi-council\" selected>Delphi Council")))
                .andExpect(content().string(not(containsString("name=\"_csrf\""))))
                .andReturn();
        assertThat(viewing.getRequest().getSession(false)).isNull();
        String before = viewing.getResponse().getContentAsString();

        // the selection needs neither a login nor a CSRF token; only the POST creates the session
        MvcResult switched = mvc.perform(post("/faction").param("faction", "other-faction"))
                .andExpect(status().isSeeOther()).andExpect(redirectedUrl(LIST)).andReturn();
        MockHttpSession session = (MockHttpSession) switched.getRequest().getSession(false);
        assertThat(session).isNotNull();
        String after = mvc.perform(get(LIST).session(session).queryParam("q", prefix))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<option value=\"other-faction\" selected>Other Faction")))
                .andReturn().getResponse().getContentAsString();

        assertThat(before).contains(nameOf(prefix, "delphi-council")).doesNotContain(nameOf(prefix, "other-faction"));
        assertThat(after).contains(nameOf(prefix, "other-faction")).doesNotContain(nameOf(prefix, "delphi-council"));

        mvc.perform(post("/faction").session(session).param("faction", "nobody")).andExpect(Notices.notFound());
        mvc.perform(get(LIST).session(session).queryParam("q", prefix))
                .andExpect(content().string(containsString(nameOf(prefix, "other-faction"))));
    }

    @Test
    void onlyTheFactionSelectionIsExemptFromCsrf() throws Exception {
        Operative operative = persist(alice, uniqueName());

        // anonymous writes still need a login
        mvc.perform(post(OPERATIVE + "new").param("name", uniqueName())).andExpect(status().isForbidden());
        mvc.perform(post(OPERATIVE + "new").with(csrf()).param("name", uniqueName()))
                .andExpect(Notices.loginRequired());
        // every other POST still needs the token, also for signed in users
        mvc.perform(post(OPERATIVE + "new").with(login(alice, "PLAYER")).param("name", uniqueName()))
                .andExpect(status().isForbidden());
        mvc.perform(post(OPERATIVE + operative.getId() + "/retire").with(login(alice, "PLAYER")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/faction/other").with(login(alice, "PLAYER"))).andExpect(status().isForbidden());
        mvc.perform(post("/logout").with(login(alice, "PLAYER"))).andExpect(status().isForbidden());
        assertThat(query.findById(operative.getId()).orElseThrow().isRetired()).isFalse();
        // signed in users switch without the token as well
        mvc.perform(post("/faction").with(login(alice, "PLAYER")).param("faction", "other-faction"))
                .andExpect(status().isSeeOther()).andExpect(redirectedUrl(LIST));
    }

    @Test
    void anonymousVisitorsSeeRetiredOperativesOnlyWhenTheyAskForThem() throws Exception {
        Operative retired = command.retire(HOME, persist(alice, uniqueName()).getId(),
                caller(alice, "PLAYER"));

        // retired operatives are the exception of ADR-041: every caller may ask for them, nobody gets 403
        mvc.perform(get(LIST).queryParam("q", retired.getName()))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(retired.getName() + "<"))))
                .andExpect(content().string(containsString("No operatives found.")));
        mvc.perform(get(LIST).queryParam("q", retired.getName()).queryParam("includeDeleted", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"" + OPERATIVE + retired.getId() + "\"")))
                .andExpect(content().string(containsString("name=\"includeDeleted\"")));
        mvc.perform(get(OPERATIVE + retired.getId())).andExpect(status().isOk())
                .andExpect(content().string(containsString("Retired")));
    }

    // ---- history of the operative (ADR-053) ----

    /** The values of the type select box of the form "Add history entry". */
    private static List<String> addOptions(final String html) {
        String select = html.substring(html.indexOf("id=\"dcis-history-add-type\""));
        select = select.substring(0, select.indexOf("</select>"));
        return java.util.regex.Pattern.compile("<option value=\"([a-z]+)\"").matcher(select).results()
                .map(match -> match.group(1)).toList();
    }

    private static final String CREATOR_NONE = "<span class=\"visually-hidden\">none</span></td>";

    private static String creatorCell(final String creator) {
        return "<td class=\"torg-history-author\" data-label=\"Creator\" title=\"" + creator + "\">" + creator + "</td>";
    }

    private String historyUrl(final Operative operative) {
        return OPERATIVE + operative.getId() + "/history";
    }

    @Test
    void detailsAndEditPagesOfferTheHistory() throws Exception {
        Operative operative = persist(alice, uniqueName());
        String url = OPERATIVE + operative.getId();

        mvc.perform(get(url))
                .andExpect(content().string(containsString("role=\"tablist\"")))
                .andExpect(content().string(containsString("aria-controls=\"dcis-pane-history\"")))
                .andExpect(content().string(containsString("hx-get=\"" + historyUrl(operative) + "\"")));
        mvc.perform(get(url + "/edit").with(login(alice, "PLAYER")))
                .andExpect(content().string(containsString("data-bs-target=\"#dcis-history-modal\"")))
                .andExpect(content().string(containsString("id=\"dcis-history-modal\"")))
                .andExpect(content().string(containsString("hx-get=\"" + historyUrl(operative) + "\"")))
                .andExpect(content().string(containsString("name=\"historyEntry\"")))
                .andExpect(content().string(containsString("value=\"Modified operative\"")));
        // The default text is English, also in the German UI (ADR-053).
        mvc.perform(get(OPERATIVE + "new").with(login(alice, "PLAYER")).queryParam("lang", "de"))
                .andExpect(content().string(containsString("value=\"Created operative\"")))
                .andExpect(content().string(not(containsString("dcis-history-modal"))));
    }

    @Test
    void theFormStoresTheHistoryTextOfTheUser() throws Exception {
        Operative operative = persist(alice, uniqueName());

        mvc.perform(post(OPERATIVE + operative.getId() + "/edit").with(login(alice, "PLAYER")).with(csrf())
                        .param("name", operative.getName()).param("historyEntry", "Synthetic correction"))
                .andExpect(status().isSeeOther());

        mvc.perform(get(historyUrl(operative)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Synthetic correction")))
                .andExpect(content().string(containsString(CREATOR_NONE)))
                .andExpect(content().string(not(containsString("<html"))));
    }

    @Test
    void theFragmentShowsWhatTheReaderMaySee() throws Exception {
        Operative operative = persist(alice, uniqueName());
        String handler = "handler" + alice.substring(5);
        HistoryOwner owner = HistoryOwner.of(operative);
        historyCommand.add(owner, HistoryType.SECRET, "secret ruling", caller(judge, "JUDGE"));
        historyCommand.add(owner, HistoryType.PUBLIC, "public note", caller(handler, "HANDLER"));

        String anonymous = mvc.perform(get(historyUrl(operative))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String privileged = mvc.perform(get(historyUrl(operative)).with(login(orga, "ORGA")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(anonymous).contains("public note").doesNotContain("secret ruling").doesNotContain(handler)
                .doesNotContain(alice).contains(CREATOR_NONE)
                .doesNotContain("dcis-history-deleted").doesNotContain("Add history entry");
        assertThat(privileged).contains("public note", "secret ruling", handler, judge, alice,
                "dcis-history-deleted", "Add history entry");
        assertThat(addOptions(privileged)).containsExactly("private", "secret");
        assertThat(anonymous).isNotEqualTo(privileged);
        String ownHandler = mvc.perform(get(historyUrl(operative)).with(login(handler, "HANDLER")))
                .andReturn().getResponse().getContentAsString();
        assertThat(ownHandler).contains(creatorCell(handler)).doesNotContain(alice);
        assertThat(addOptions(ownHandler)).containsExactly("public", "private");
        mvc.perform(get(historyUrl(operative)).with(login(orga, "ORGA")).queryParam("type", "secret"))
                .andExpect(content().string(containsString("secret ruling")))
                .andExpect(content().string(not(containsString("public note"))));
        mvc.perform(get(historyUrl(operative)).queryParam("type", "unknown"))
                .andExpect(content().string(containsString("public note")));
    }

    @Test
    void theFragmentPagesAndHidesDeletedEntries() throws Exception {
        Operative operative = persist(alice, uniqueName());
        HistoryOwner owner = HistoryOwner.of(operative);
        OperativeCaller judgeCaller = caller(judge, "JUDGE");
        for (int i = 0; i < 10; i++) {
            historyCommand.add(owner, HistoryType.PUBLIC, "entry-" + i, judgeCaller);
        }
        historyPersistence.append(HistoryEntry.of(HistoryOwnerType.OPERATIVE, operative.getId(),
                user(judge).profileId(),
                HistoryType.PUBLIC, "deleted-entry", java.time.Clock.systemUTC()).toBuilder()
                .deleted(java.time.OffsetDateTime.now()).build());

        mvc.perform(get(historyUrl(operative)))
                .andExpect(content().string(containsString("Page 1 of 2")))
                .andExpect(content().string(containsString("hx-get=\"" + historyUrl(operative) + "?page=2\"")))
                .andExpect(content().string(not(containsString("deleted-entry"))));
        // the operative was created outside a request, so its first entry uses the default language of the JVM
        mvc.perform(get(historyUrl(operative)).queryParam("page", "2"))
                .andExpect(content().string(containsString("Page 2 of 2")))
                .andExpect(content().string(not(containsString("entry-0"))))
                .andExpect(content().string(containsString("hx-get=\"" + historyUrl(operative) + "?page=1\"")));
        mvc.perform(get(historyUrl(operative)).queryParam("includeDeleted", "true").queryParam("type", "public")
                        .with(login(orga, "ORGA")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("deleted-entry")))
                .andExpect(content().string(containsString("?type=public&amp;includeDeleted=true&amp;page=2")));
        mvc.perform(get(historyUrl(operative)).queryParam("includeDeleted", "true")).andExpect(status().isForbidden());
        mvc.perform(get(historyUrl(operative)).queryParam("includeDeleted", "true").with(login(alice, "PLAYER")))
                .andExpect(status().isForbidden());
        mvc.perform(get(historyUrl(operative)).queryParam("faction", "other-faction")).andExpect(Notices.notFound());
    }

    @Test
    void allowedRolesAddEntriesInTheFragment() throws Exception {
        Operative operative = persist(alice, uniqueName());

        mvc.perform(post(historyUrl(operative)).with(login(judge, "JUDGE")).with(csrf())
                        .param("type", "secret").param("data", "Synthetic ruling"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Synthetic ruling")))
                .andExpect(content().string(containsString("id=\"dcis-history\"")));
        mvc.perform(post(historyUrl(operative)).with(login(judge, "JUDGE")).with(csrf()).param("type", "public"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("Data is required.")));
        mvc.perform(post(historyUrl(operative)).with(login(judge, "JUDGE")).with(csrf()).header("HX-Request", "true")
                        .param("type", "public").param("data", " "))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Data is required.")));
        mvc.perform(post(historyUrl(operative)).with(login(alice, "PLAYER")).with(csrf())
                        .param("type", "public").param("data", "Mine"))
                .andExpect(status().isForbidden());
        mvc.perform(post(historyUrl(operative)).with(csrf()).param("type", "public").param("data", "Anonymous"))
                .andExpect(Notices.loginRequired());
        mvc.perform(post(historyUrl(operative)).with(login(judge, "JUDGE")).param("type", "public")
                .param("data", "No token")).andExpect(status().isForbidden());
    }

    @Test
    void anOperativeWithoutAChoiceBelongsToTheDelphiCouncilAndCoreEarth() throws Exception {
        MockHttpSession session = new MockHttpSession();
        mvc.perform(post("/faction").session(session).param("faction", "other-faction")).andExpect(status().isSeeOther());

        MockHttpServletResponse response = mvc.perform(post(OPERATIVE + "new").session(session)
                        .with(login(alice, "PLAYER")).with(csrf()).param("name", uniqueName()))
                .andExpect(status().isSeeOther()).andReturn().getResponse();
        Operative saved = query.findById(UUID.fromString(idOf(response))).orElseThrow();
        assertThat(saved.getFaction()).isEqualTo(HOME);
        assertThat(saved.getCosm()).isEqualTo("core-earth");

        // a refused form keeps the chosen faction; an unknown cosm and an unknown faction are refused
        mvc.perform(post(OPERATIVE + "new").with(login(alice, "PLAYER")).with(csrf()).param("name", uniqueName())
                        .param("faction", "other-faction").param("cosm", "atlantis"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("Cosm is not a known cosm.")))
                .andExpect(content().string(containsString(
                        "<option value=\"other-faction\" selected>Other Faction</option>")));
        mvc.perform(post(OPERATIVE + "new").with(login(alice, "PLAYER")).with(csrf()).param("name", uniqueName())
                .param("faction", "nobody")).andExpect(Notices.notFound());
    }
}
