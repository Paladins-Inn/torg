/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.TestSsoRegistration;
import de.paladinsinn.torg.dcis.TestcontainersConfiguration;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The server rendered UI (ADR-020, ADR-021, ADR-043, ADR-044): public read-only pages, tenant path, language switch,
 * and the signed in forms with CSRF protection.
 */
@SpringBootTest(properties = "dcis.catalog.factions=delphi-council,other-faction")
@Import({TestcontainersConfiguration.class, TestSsoRegistration.class})
class OperativeWebIT {
    private static final String FACTION = "/delphi-council/";
    private static final byte[] PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR4nGP4z8DwHwAFAAH/iZk9HQAAAABJRU5ErkJggg==");
    private static final Pattern IMAGE_SRC = Pattern.compile("src=\"(/images/[0-9a-f-]{36})\"");

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private OperativeCommand command;
    @Autowired
    private OperativeQuery query;

    private MockMvc mvc;
    private String alice;
    private String bob;
    private String orga;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        String run = UUID.randomUUID().toString().substring(0, 8);
        alice = "alice" + run;
        bob = "bob" + run;
        orga = "orga" + run;
    }

    private static RequestPostProcessor login(final String name, final String... roles) {
        return oidcLogin().idToken(token -> token.subject(name).claim("preferred_username", name))
                .authorities(Arrays.stream(roles).<GrantedAuthority>map(role -> new SimpleGrantedAuthority("ROLE_" + role)).toList());
    }

    private static String uniqueName() {
        return "Op-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private Operative persist(final String owner, final String name) {
        return command.save("delphi-council", query.newOperative("delphi-council", owner).toBuilder().name(name)
                .occupation("Realm Runner").description("Experienced field operator").build(),
                new OperativeCaller(owner, Set.of("PLAYER")));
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

        MvcResult result = mvc.perform(get(FACTION).queryParam("q", name))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_LANGUAGE, "en-GB"))
                .andExpect(header().stringValues(HttpHeaders.VARY, org.hamcrest.Matchers.hasItem("HX-Request")))
                .andExpect(content().string(containsString("<html lang=\"en-GB\">")))
                .andExpect(content().string(containsString(name)))
                .andExpect(content().string(containsString("href=\"" + FACTION + operative.getId() + "\"")))
                .andExpect(content().string(containsString("Core Earth")))
                .andExpect(content().string(containsString("β - Beta")))
                .andExpect(content().string(containsString("Realm Runner")))
                .andExpect(content().string(containsString("Log in")))
                .andExpect(content().string(containsString("/oauth2/authorization/sso")))
                .andExpect(content().string(not(containsString("Register New Operator"))))
                .andExpect(content().string(not(containsString("secret-notes"))))
                .andExpect(content().string(not(containsString("name=\"_csrf\""))))
                .andReturn();

        assertThat(result.getRequest().getSession(false)).isNull();
    }

    @Test
    void theListIsAlsoServedWithoutTrailingSlashAndAsHtmxFragment() throws Exception {
        String name = uniqueName();
        persist(alice, name);

        mvc.perform(get("/delphi-council").queryParam("q", name)).andExpect(status().isOk())
                .andExpect(content().string(containsString("<html")));

        mvc.perform(get(FACTION).queryParam("q", name).header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(header().stringValues(HttpHeaders.VARY, org.hamcrest.Matchers.hasItem("HX-Request")))
                .andExpect(content().string(containsString("id=\"dcis-results\"")))
                .andExpect(content().string(containsString(name)))
                .andExpect(content().string(not(containsString("<html"))));

        mvc.perform(get(FACTION).queryParam("q", "nobody-" + UUID.randomUUID()).queryParam("clearance", "unknown"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("No operatives found.")));
    }

    @Test
    void theListIsPagedAndKeepsTheFilter() throws Exception {
        String prefix = "Page" + UUID.randomUUID().toString().substring(0, 6);
        for (int i = 0; i < 13; i++) {
            persist(alice, prefix + "-" + i);
        }

        mvc.perform(get(FACTION).queryParam("q", prefix).queryParam("cosm", "core-earth")
                        .queryParam("clearance", "alpha").queryParam("includeRetired", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Page 1 of 2")))
                .andExpect(content().string(containsString("13 operatives found")))
                .andExpect(content().string(containsString("q=" + prefix + "&amp;cosm=core-earth&amp;clearance=alpha"
                        + "&amp;includeRetired=true&amp;page=2")));
        mvc.perform(get(FACTION).queryParam("q", prefix).queryParam("page", "2"))
                .andExpect(content().string(containsString("Page 2 of 2")))
                .andExpect(content().string(containsString("q=" + prefix + "&amp;page=1")));
        // a page before the first one is the first one
        mvc.perform(get(FACTION).queryParam("q", prefix).queryParam("page", "-4"))
                .andExpect(content().string(containsString("Page 1 of 2")));
    }

    @Test
    void anonymousVisitorsReadTheDetailsWithoutPlayerNotesAndEditControls() throws Exception {
        Operative operative = persistWithNotes(alice, uniqueName());

        MvcResult result = mvc.perform(get(FACTION + operative.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(operative.getName())))
                .andExpect(content().string(containsString("Experienced field operator")))
                .andExpect(content().string(containsString("60 (β - Beta)")))
                .andExpect(content().string(containsString("Active")))
                .andExpect(content().string(containsString("Last modified")))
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
        String url = FACTION + operative.getId();

        mvc.perform(get(url).with(login(alice, "PLAYER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"" + url + "/edit\"")))
                .andExpect(content().string(containsString(alice)))
                .andExpect(content().string(containsString("Register New Operator")))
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
                new OperativeCaller(alice, Set.of("PLAYER")));

        mvc.perform(get(FACTION + operative.getId()))
                .andExpect(content().string(containsString("src=\"https://example.org/jane.png\"")))
                .andExpect(content().string(containsString("referrerpolicy=\"no-referrer\"")));
        mvc.perform(get(FACTION).queryParam("q", operative.getName()))
                .andExpect(content().string(containsString("src=\"https://example.org/jane.png\"")));
    }

    @Test
    void theLanguageIsSwitchedWithAParameterAndRemembered() throws Exception {
        Operative retired = persist(alice, uniqueName());
        retired = command.retire("delphi-council", retired.getId(), new OperativeCaller(alice, Set.of("PLAYER")));
        String url = FACTION + retired.getId();

        mvc.perform(get(url).queryParam("lang", "de"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_LANGUAGE, "de"))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("TORG_LANG=de")))
                .andExpect(content().string(containsString("<html lang=\"de\">")))
                .andExpect(content().string(containsString("Ausgeschieden")))
                .andExpect(content().string(containsString("Kernerde")))
                .andExpect(content().string(containsString("Operator-Details")))
                .andExpect(content().string(containsString("Anmelden")));
        mvc.perform(get(url).header("Accept-Language", "fr"))
                .andExpect(content().string(containsString("Terre Noyau")))
                .andExpect(content().string(containsString("Retraité")));
        mvc.perform(get(url).cookie(new jakarta.servlet.http.Cookie("TORG_LANG", "es-ES")))
                .andExpect(content().string(containsString("Tierra Núcleo")))
                .andExpect(content().string(containsString("Retirado")));
        mvc.perform(get(url).queryParam("lang", "xx"))
                .andExpect(content().string(containsString("Core Earth")));
        mvc.perform(get(FACTION).queryParam("lang", "de").queryParam("q", "abc"))
                .andExpect(content().string(containsString("type=\"hidden\" name=\"q\" value=\"abc\"")));
    }

    @Test
    void theFactionSwitchLeadsToTheOtherTenant() throws Exception {
        mvc.perform(get("/")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl(FACTION));
        mvc.perform(get("/").queryParam("faction", "other-faction"))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/other-faction/"));
        mvc.perform(get("/").queryParam("faction", "other-faction").queryParam("to", "new"))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/other-faction/new"));
        mvc.perform(get("/").queryParam("faction", "nobody")).andExpect(status().isNotFound())
                .andExpect(content().string(containsString("Not found")));

        mvc.perform(get("/other-faction/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<option value=\"other-faction\" selected>Other Faction")));
        mvc.perform(get("/nobody/")).andExpect(status().isNotFound());
    }

    @Test
    void operativesOfOtherFactionsAreNotFound() throws Exception {
        Operative operative = persist(alice, uniqueName());

        mvc.perform(get("/other-faction/" + operative.getId())).andExpect(status().isNotFound());
        mvc.perform(get(FACTION + UUID.randomUUID())).andExpect(status().isNotFound())
                .andExpect(content().string(containsString("The faction or the operative does not exist.")));
        mvc.perform(get("/other-faction/" + operative.getId() + "/edit").with(login(alice, "PLAYER")))
                .andExpect(status().isNotFound());
    }

    @Test
    void staticResourcesArePublic() throws Exception {
        mvc.perform(get("/themes/dcis/dcis.css")).andExpect(status().isOk());
        mvc.perform(get("/js/csrf.js")).andExpect(status().isOk());
        mvc.perform(get("/js/dcis.js")).andExpect(status().isOk());
        mvc.perform(get("/webjars/bootstrap/dist/css/bootstrap.min.css")).andExpect(status().isOk());
    }

    @Test
    void writingNeedsALogin() throws Exception {
        Operative operative = persist(alice, uniqueName());

        for (String path : new String[] {FACTION + "new", FACTION + operative.getId() + "/edit"}) {
            mvc.perform(get(path)).andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/oauth2/authorization/sso"));
        }
        for (String path : new String[] {FACTION + "new", FACTION + operative.getId() + "/edit",
                FACTION + operative.getId() + "/retire", FACTION + operative.getId() + "/pseudonymize"}) {
            mvc.perform(post(path).with(csrf())).andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/oauth2/authorization/sso"));
        }
    }

    @Test
    void formsRejectRequestsWithoutCsrfToken() throws Exception {
        Operative operative = persist(alice, uniqueName());

        mvc.perform(post(FACTION + "new").with(login(alice, "PLAYER")).param("name", "No-Csrf"))
                .andExpect(status().isForbidden());
        mvc.perform(post(FACTION + operative.getId() + "/pseudonymize").with(login(alice, "PLAYER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void playersRegisterANewOperative() throws Exception {
        String name = uniqueName();

        mvc.perform(get(FACTION + "new").with(login(alice, "PLAYER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"_csrf\"")))
                .andExpect(content().string(containsString("enctype=\"multipart/form-data\"")))
                .andExpect(content().string(containsString("<option value=\"core-earth\" selected>Core Earth")))
                .andExpect(content().string(containsString("disabled")))
                .andExpect(content().string(not(containsString("name=\"notes\""))))
                .andExpect(content().string(not(containsString("name=\"xp\""))));

        MockHttpServletResponse response = mvc.perform(post(FACTION + "new").with(login(alice, "PLAYER")).with(csrf())
                        .param("name", name).param("cosm", "tharkold").param("occupation", "Pilot")
                        .param("description", "Hello").param("portraitUrl", "https://example.org/a.png")
                        .param("xp", "999").param("notes", "sneaky"))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrlPattern(FACTION + "*")).andReturn().getResponse();

        Operative saved = query.findById("delphi-council", UUID.fromString(idOf(response))).orElseThrow();
        assertThat(saved.getNameSpace()).isEqualTo(alice);
        assertThat(saved.getCosm()).isEqualTo("tharkold");
        assertThat(saved.getXp()).isZero();
        assertThat(saved.getNotes()).isNull();
        assertThat(saved.getPortraitUrl()).isEqualTo("https://example.org/a.png");
        mvc.perform(get(response.getRedirectedUrl())).andExpect(content().string(containsString("Tharkold")));
    }

    @Test
    void invalidInputIsShownAgainInTheForm() throws Exception {
        mvc.perform(post(FACTION + "new").with(login(alice, "PLAYER")).with(csrf())
                        .param("name", "x").param("cosm", "atlantis").param("occupation", "Pilot")
                        .param("portraitUrl", "ftp://example.org/a.png"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("Name must be between 3 and 100 characters long.")))
                .andExpect(content().string(containsString("Cosm is not a known cosm.")))
                .andExpect(content().string(containsString("Portrait must be an uploaded image or an https URL.")))
                .andExpect(content().string(containsString("value=\"x\"")))
                .andExpect(content().string(containsString("value=\"Pilot\"")));
        mvc.perform(post(FACTION + "new").with(login(alice, "PLAYER")).with(csrf()).param("lang", "de")
                        .param("name", "x"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("Name muss zwischen 3 und 100 Zeichen lang sein.")));
        mvc.perform(post(FACTION + "new").with(login(alice, "PLAYER")).with(csrf()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("Name is required.")));
    }

    @Test
    void portraitsCanBeUploadedAndAreRemovedWhenReplaced() throws Exception {
        MockMultipartFile file = new MockMultipartFile("portraitFile", "portrait.png", "image/png", PNG);

        MockHttpServletResponse created = mvc.perform(multipart(FACTION + "new").file(file)
                        .with(login(alice, "PLAYER")).with(csrf()).param("name", uniqueName())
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

        mvc.perform(multipart(FACTION + "new").file(notAnImage).with(login(alice, "PLAYER")).with(csrf())
                        .param("name", name))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("not a valid PNG, JPEG or WebP image")))
                .andExpect(content().string(containsString("value=\"" + name + "\"")));
        // an image that is stored, but then the data is rejected, leaves no image behind
        MockMultipartFile file = new MockMultipartFile("portraitFile", "portrait.png", "image/png", PNG);
        mvc.perform(multipart(FACTION + "new").file(file).with(login(alice, "PLAYER")).with(csrf()).param("name", "x"))
                .andExpect(status().isUnprocessableContent());
        // an empty file field is no upload
        mvc.perform(multipart(FACTION + "new")
                        .file(new MockMultipartFile("portraitFile", "", "application/octet-stream", new byte[0]))
                        .with(login(alice, "PLAYER")).with(csrf()).param("name", uniqueName()))
                .andExpect(status().isSeeOther());
    }

    @Test
    void ownersEditTheirProfileButOnlyOrgaChangesXpAndNotes() throws Exception {
        Operative operative = persistWithNotes(alice, uniqueName());
        String url = FACTION + operative.getId();

        mvc.perform(get(url + "/edit").with(login(alice, "PLAYER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"" + operative.getName() + "\"")))
                .andExpect(content().string(containsString("Pseudonymize")))
                .andExpect(content().string(not(containsString("secret-notes"))))
                .andExpect(content().string(not(containsString("name=\"xp\""))));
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
            mvc.perform(post(FACTION + operative.getId() + "/edit").with(login(orga, "ORGA")).with(csrf())
                            .param("name", operative.getName()).param("xp", xp))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(content().string(containsString("The XP must be a whole number of zero or more.")));
        }
        mvc.perform(post(FACTION + operative.getId() + "/edit").with(login(orga, "ORGA")).with(csrf())
                        .param("name", operative.getName()).param("xp", " "))
                .andExpect(status().isSeeOther());
    }

    @Test
    void otherPlayersMayNotEdit() throws Exception {
        Operative operative = persist(alice, uniqueName());
        String url = FACTION + operative.getId();

        mvc.perform(get(url + "/edit").with(login(bob, "PLAYER")))
                .andExpect(status().isForbidden())
                .andExpect(content().string(containsString("Access denied")));
        mvc.perform(post(url + "/edit").with(login(bob, "PLAYER")).with(csrf()).param("name", "Hijacked"))
                .andExpect(status().isForbidden());
        mvc.perform(post(url + "/retire").with(login(bob, "PLAYER")).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(post(url + "/pseudonymize").with(login(bob, "PLAYER")).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(post(FACTION + UUID.randomUUID() + "/edit").with(login(bob, "PLAYER")).with(csrf())
                        .param("name", "Ghost-Writer"))
                .andExpect(status().isNotFound());
        mvc.perform(post(FACTION + UUID.randomUUID() + "/retire").with(login(bob, "PLAYER")).with(csrf()))
                .andExpect(status().isNotFound());
        mvc.perform(post("/nobody/" + UUID.randomUUID() + "/pseudonymize").with(login(bob, "PLAYER")).with(csrf()))
                .andExpect(status().isNotFound());
    }

    @Test
    void ownersRetireAndPseudonymizeTheirOperative() throws Exception {
        Operative retired = persist(alice, uniqueName());
        Operative pseudonymized = persist(alice, uniqueName());

        mvc.perform(post(FACTION + retired.getId() + "/retire").with(login(alice, "PLAYER")).with(csrf()))
                .andExpect(status().isSeeOther()).andExpect(redirectedUrl(FACTION + retired.getId()));
        mvc.perform(get(FACTION + retired.getId())).andExpect(content().string(containsString("Retired")));
        mvc.perform(get(FACTION + retired.getId() + "/edit").with(login(alice, "PLAYER")))
                .andExpect(content().string(not(containsString("dcis-retire-modal"))));

        mvc.perform(get(FACTION + pseudonymized.getId() + "/edit").with(login(alice, "PLAYER")))
                .andExpect(content().string(containsString("dcis-pseudonymize-modal")))
                .andExpect(content().string(containsString("dcis-retire-modal")));
        mvc.perform(post(FACTION + pseudonymized.getId() + "/pseudonymize").with(login(alice, "PLAYER")).with(csrf()))
                .andExpect(status().isSeeOther());
        mvc.perform(get(FACTION + pseudonymized.getId()).with(login(orga, "ORGA")))
                .andExpect(content().string(containsString("pseudonym-" + pseudonymized.getId().toString()
                        .replace("-", ""))))
                .andExpect(content().string(containsString("torganized-play")));
    }

    @Test
    void signedInUsersLogOutWithAPost() throws Exception {
        mvc.perform(post("/logout").with(login(alice, "PLAYER")).with(csrf()))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/"));
        mvc.perform(post("/logout").with(login(alice, "PLAYER"))).andExpect(status().isForbidden());
    }

    @Test
    void theErrorPageIsLocalized() throws Exception {
        ResultActions result = mvc.perform(get(FACTION + UUID.randomUUID()).queryParam("lang", "de"));

        result.andExpect(status().isNotFound()).andExpect(content().string(containsString("Nicht gefunden")));
    }
}
