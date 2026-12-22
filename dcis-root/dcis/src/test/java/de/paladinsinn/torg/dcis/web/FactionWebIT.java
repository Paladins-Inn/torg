/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.TestSsoRegistration;
import de.paladinsinn.torg.dcis.TestUserProfiles;
import de.paladinsinn.torg.dcis.TestcontainersConfiguration;
import de.paladinsinn.torg.dcis.application.port.in.FactionCommand;
import de.paladinsinn.torg.dcis.application.port.in.FactionNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.FactionQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The faction pages of the UI (ADR-043, ADR-053): public list, detail, and history; create, edit, and delete for
 * {@code ORGA} and {@code ADMIN} only; the UUID and the slug path of a faction. Every faction a test creates is deleted
 * again, because other tests of the shared database expect exactly the factions of the test data.
 */
@SpringBootTest
@Import({TestcontainersConfiguration.class, TestSsoRegistration.class})
class FactionWebIT {
    private static final String LIST = "/factions";
    private static final String HOME = "delphi-council";
    /** The id of the seed faction of the test data; it begins with a letter of a to f. */
    private static final String HOME_ID = "d0489453-ced8-4a79-a6fd-dcdd5bbdb725";
    private static final OperativeCaller ORGA = new OperativeCaller("orga", Set.of("ORGA"));

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private FactionCommand factions;
    @Autowired
    private FactionQuery factionQuery;
    @Autowired
    private OperativeCommand operatives;
    @Autowired
    private OperativeQuery operativeQuery;
    @Autowired
    private UserProfileLogin profileLogin;

    private MockMvc mvc;
    private final List<String> created = new ArrayList<>();
    private TestUserProfiles.Users users;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        users = new TestUserProfiles.Users(profileLogin);
    }

    @AfterEach
    void deleteCreatedFactions() {
        for (String slug : created) {
            try {
                factions.deleteBySlug(slug, ORGA);
            } catch (FactionNotFoundException alreadyDeleted) {
                // the test deleted it itself
            }
        }
    }

    /** The web login with the user profile of the user (ADR-056); the user names are unique to this class. */
    private RequestPostProcessor login(final String name, final String... roles) {
        return users.get("factions-" + name).login(roles);
    }

    private String uniqueSlug() {
        String slug = "test-" + UUID.randomUUID().toString().substring(0, 8);
        created.add(slug);
        return slug;
    }

    private Faction persist(final String name) {
        return factions.create(Faction.builder().slug(uniqueSlug()).name(name).description("Invented faction.")
                .cosm("core-earth").build(), ORGA);
    }

    @Test
    void anonymousVisitorsReadTheListWithoutASession() throws Exception {
        MvcResult result = mvc.perform(get(LIST))
                .andExpect(status().isOk())
                .andExpect(header().stringValues(HttpHeaders.VARY, org.hamcrest.Matchers.hasItem("HX-Request")))
                .andExpect(content().string(containsString("<html")))
                .andExpect(content().string(containsString("href=\"/factions/delphi-council\"")))
                .andExpect(content().string(containsString("Delphi Council")))
                .andExpect(content().string(containsString("Other Faction")))
                // Without the right to create factions, the sidebar shows one link to the list, without the create link.
                .andExpect(content().string(containsString(
                        "href=\"/factions\"><i class=\"bi bi-flag me-2\" aria-hidden=\"true\"></i>Factions</a>")))
                .andExpect(content().string(not(containsString("New Faction"))))
                .andReturn();
        assertThat(result.getRequest().getSession(false)).isNull();

        mvc.perform(get(LIST + "/").header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"dcis-factions\"")))
                .andExpect(content().string(containsString("Delphi Council")))
                .andExpect(content().string(not(containsString("<html"))));

        mvc.perform(get(LIST).queryParam("page", "-3").queryParam("lang", "de"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Fraktionen")))
                .andExpect(content().string(containsString("Delphi-Rat")));
    }

    @Test
    void anonymousVisitorsReadTheDetailsAndTheHistory() throws Exception {
        MvcResult result = mvc.perform(get(LIST + "/" + HOME))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Delphi Council")))
                .andExpect(content().string(containsString("Core-Earth organization")))
                .andExpect(content().string(containsString(HOME_ID)))
                .andExpect(content().string(containsString("hx-get=\"/factions/delphi-council/history\"")))
                .andExpect(content().string(not(containsString("/edit"))))
                .andExpect(content().string(not(containsString("/delete"))))
                .andReturn();
        assertThat(result.getRequest().getSession(false)).isNull();

        mvc.perform(get(LIST + "/" + HOME + "/history"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"dcis-history\"")))
                .andExpect(content().string(not(containsString("<html"))));
    }

    @Test
    void aUuidThatBeginsWithALetterReachesTheIdPage() throws Exception {
        assertThat(HOME_ID).matches("[a-f].*");

        mvc.perform(get(LIST + "/" + HOME_ID))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Delphi Council")));
        mvc.perform(get(LIST + "/" + HOME_ID + "/history"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"dcis-history\"")));

        for (String unknown : new String[] {"a3f10000-0000-4000-8000-000000000099", "no-such-faction"}) {
            mvc.perform(get(LIST + "/" + unknown))
                    .andExpect(status().isNotFound())
                    .andExpect(content().string(containsString("The faction does not exist.")))
                    .andExpect(content().string(containsString("href=\"/factions\"")));
            mvc.perform(get(LIST + "/" + unknown + "/history")).andExpect(status().isNotFound());
        }
    }

    @Test
    void orgaCreatesEditsAndDeletesAFactionBySlug() throws Exception {
        String slug = uniqueSlug();

        mvc.perform(get(LIST + "/new").with(login("orga", "ORGA")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("New Faction")))
                .andExpect(content().string(containsString("name=\"slug\"")))
                .andExpect(content().string(containsString("<select class=\"form-select\" id=\"f-cosm\" name=\"cosm\"")))
                .andExpect(content().string(containsString("<option value=\"core-earth\" selected>Core Earth</option>")))
                .andExpect(content().string(containsString("<option value=\"tharkold\">Tharkold</option>")))
                .andExpect(content().string(not(containsString("value=\"universal\""))))
                .andExpect(content().string(containsString("name=\"systemName\"")))
                .andExpect(content().string(containsString("value=\"Created faction\"")));
        mvc.perform(post(LIST + "/new").with(login("orga", "ORGA")).with(csrf())
                        .param("slug", slug).param("name", "Invented Order").param("description", "Made up.")
                        .param("cosm", "tharkold").param("systemName", "Invented System")
                        .param("historyEntry", ""))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrl(LIST + "/" + slug));

        mvc.perform(get(LIST + "/" + slug).with(login("orga", "ORGA")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Invented Order")))
                .andExpect(content().string(containsString("Made up.")))
                .andExpect(content().string(containsString("<span class=\"badge badge-cosm badge-cosm-tharkold\">Tharkold</span>")))
                .andExpect(content().string(containsString("Invented System")))
                .andExpect(content().string(containsString("<code>59e13c3d-c815-4c40-af50-8b788ecb43ff</code>")))
                .andExpect(content().string(containsString("href=\"/factions/" + slug + "/edit\"")))
                .andExpect(content().string(containsString("action=\"/factions/" + slug + "/delete\"")));
        mvc.perform(get(LIST + "/" + slug + "/edit").with(login("orga", "ORGA")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Edit Faction")))
                .andExpect(content().string(containsString("value=\"Modified faction\"")))
                .andExpect(content().string(not(containsString("name=\"slug\""))))
                .andExpect(content().string(not(containsString("name=\"cosm\""))))
                .andExpect(content().string(containsString("badge-cosm-tharkold")))
                .andExpect(content().string(containsString("value=\"Invented System\"")))
                .andExpect(content().string(containsString("<code>59e13c3d-c815-4c40-af50-8b788ecb43ff</code>")));
        mvc.perform(post(LIST + "/" + slug + "/edit").with(login("orga", "ORGA")).with(csrf())
                        .param("slug", "other-slug").param("cosm", "aysle").param("systemName", " ")
                        .param("name", "Renamed Order").param("description", "")
                        .param("historyEntry", "Renamed for the test"))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrl(LIST + "/" + slug));

        Faction changed = factionQuery.findBySlug(slug).orElseThrow();
        assertThat(changed.getName()).isEqualTo("Renamed Order");
        assertThat(changed.getDescription()).isNull();
        assertThat(changed.getSystemName()).isNull();
        assertThat(changed.getCosm()).as("the cosm never changes").isEqualTo("tharkold");
        assertThat(changed.getCosmId().toString()).isEqualTo("59e13c3d-c815-4c40-af50-8b788ecb43ff");
        mvc.perform(get(LIST + "/" + slug + "/history").with(login("orga", "ORGA")))
                .andExpect(content().string(containsString("Renamed for the test")))
                .andExpect(content().string(containsString("Created faction")));

        mvc.perform(post(LIST + "/" + slug + "/delete").with(login("orga", "ORGA")).with(csrf()))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrl(LIST));
        mvc.perform(get(LIST + "/" + slug)).andExpect(status().isNotFound());
        mvc.perform(post(LIST + "/" + slug + "/delete").with(login("orga", "ORGA")).with(csrf()))
                .andExpect(status().isNotFound());
        mvc.perform(get(LIST)).andExpect(content().string(not(containsString(slug))));
    }

    @Test
    void theCosmLogoAndTheSystemNameOfTheSelectedFactionAreTheBrand() throws Exception {
        String slug = uniqueSlug();
        factions.create(Faction.builder().slug(slug).name("Invented Order").cosm("living-land")
                .systemName("<script>alert('x')</script> Own System").build(), ORGA);
        MockHttpSession session = new MockHttpSession();

        // the default faction: the default name, the logo of its cosm
        mvc.perform(get(LIST))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<title>Factions - DCIS</title>")))
                .andExpect(content().string(containsString("src=\"/themes/dcis/icons/cosm_core_earth.webp\" alt=\"\"")))
                .andExpect(content().string(containsString("<span class=\"dcis-brand-name\">DCIS</span>")));

        mvc.perform(post("/faction").session(session).param("faction", slug)).andExpect(status().isSeeOther());
        String page = mvc.perform(get(LIST).session(session)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(page).contains("src=\"/themes/dcis/icons/cosm_living_land.webp\" alt=\"\"")
                .contains("&lt;script&gt;alert('x')&lt;/script&gt; Own System</span>")
                .contains("<title>Factions - &lt;script&gt;")
                .doesNotContain("<script>alert").doesNotContain("cosm_core_earth.webp\" alt");
        mvc.perform(get("/themes/dcis/icons/cosm_living_land.webp")).andExpect(status().isOk());
    }

    @Test
    void invalidCosmsAreShownAgainInTheForm() throws Exception {
        mvc.perform(post(LIST + "/new").with(login("orga", "ORGA")).with(csrf())
                        .param("slug", uniqueSlug()).param("name", "Invented Order").param("cosm", "atlantis"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("Cosm is not a known cosm.")));
        // a blank cosm is the default cosm
        String slug = uniqueSlug();
        mvc.perform(post(LIST + "/new").with(login("orga", "ORGA")).with(csrf())
                        .param("slug", slug).param("name", "Invented Order").param("cosm", " "))
                .andExpect(status().isSeeOther());
        assertThat(factionQuery.findBySlug(slug).orElseThrow().getCosm()).isEqualTo("core-earth");
    }

    @Test
    void adminEditsAndDeletesAFactionById() throws Exception {
        Faction faction = persist("Invented Order");
        String url = LIST + "/" + faction.getId();

        mvc.perform(get(url + "/edit").with(login("admin", "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("action=\"/factions/" + faction.getSlug() + "/edit\"")));
        mvc.perform(post(url + "/edit").with(login("admin", "ADMIN")).with(csrf())
                        .param("name", "Renamed by id").param("description", "New text"))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrl(LIST + "/" + faction.getSlug()));
        assertThat(factionQuery.findById(faction.getId()).orElseThrow().getName()).isEqualTo("Renamed by id");

        mvc.perform(post(url + "/delete").with(login("admin", "ADMIN")).with(csrf()))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrl(LIST));
        assertThat(factionQuery.findById(faction.getId())).isEmpty();
    }

    @Test
    void invalidInputIsShownAgainInTheForm() throws Exception {
        mvc.perform(post(LIST + "/new").with(login("orga", "ORGA")).with(csrf())
                        .param("slug", "A-b").param("name", " ").param("description", "Kept text"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("The faction could not be saved:")))
                .andExpect(content().string(containsString("Slug must start with a lowercase letter")))
                .andExpect(content().string(containsString("Name is required.")))
                .andExpect(content().string(containsString("value=\"A-b\"")))
                .andExpect(content().string(containsString("Kept text")));

        mvc.perform(post(LIST + "/new").with(login("orga", "ORGA")).with(csrf())
                        .param("slug", HOME).param("name", "A second council").param("cosm", "core-earth"))
                .andExpect(status().isConflict())
                .andExpect(content().string(containsString("delphi-council is already used by a faction")))
                .andExpect(content().string(containsString("value=\"A second council\"")));

        Faction faction = persist("Invented Order");
        mvc.perform(post(LIST + "/" + faction.getSlug() + "/edit").with(login("orga", "ORGA")).with(csrf())
                        .param("name", ""))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("Name is required.")))
                .andExpect(content().string(containsString("Edit Faction")));
        assertThat(factionQuery.findBySlug(faction.getSlug()).orElseThrow().getName()).isEqualTo("Invented Order");
    }

    @Test
    void newIsTheCreateFormAndNeverTheSlugOfAFaction() throws Exception {
        // /factions/new is the action path of the create form: the slug new is reserved, so no faction page hides it.
        assertThat(factionQuery.findBySlug("new")).isEmpty();
        mvc.perform(get(LIST + "/new").with(login("orga", "ORGA")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("New Faction")))
                .andExpect(content().string(containsString("name=\"slug\"")))
                .andExpect(content().string(not(containsString("Faction Details"))));

        mvc.perform(post(LIST + "/new").with(login("orga", "ORGA")).with(csrf())
                        .param("slug", "new").param("name", "Reserved Order"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("The faction could not be saved:")))
                .andExpect(content().string(containsString("Slug must not be new, because new is reserved.")))
                .andExpect(content().string(containsString("value=\"Reserved Order\"")));
        assertThat(factionQuery.findBySlug("new")).isEmpty();

        // The pages below /factions/new are no pages of a faction.
        for (String path : new String[] {LIST + "/new/edit", LIST + "/new/history"}) {
            mvc.perform(get(path).with(login("orga", "ORGA"))).andExpect(status().isNotFound());
        }
        mvc.perform(post(LIST + "/new/delete").with(login("orga", "ORGA")).with(csrf()))
                .andExpect(status().isNotFound());
    }

    @Test
    void playersMayReadButNotChangeFactions() throws Exception {
        Faction faction = persist("Invented Order");
        String bySlug = LIST + "/" + faction.getSlug();
        String byId = LIST + "/" + faction.getId();

        mvc.perform(get(LIST).with(login("player", "PLAYER")))
                .andExpect(status().isOk())
                // Without the right to create factions, the sidebar shows one link to the list, without the create link.
                .andExpect(content().string(containsString(
                        "href=\"/factions\"><i class=\"bi bi-flag me-2\" aria-hidden=\"true\"></i>Factions</a>")))
                .andExpect(content().string(not(containsString("New Faction"))));
        mvc.perform(get(bySlug).with(login("player", "PLAYER")))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("/edit"))));

        for (String path : new String[] {LIST + "/new", bySlug + "/edit", byId + "/edit"}) {
            mvc.perform(get(path).with(login("player", "PLAYER")))
                    .andExpect(status().isForbidden())
                    .andExpect(content().string(containsString("Only the organisation and administrators")));
        }
        for (String path : new String[] {LIST + "/new", bySlug + "/edit", byId + "/edit", bySlug + "/delete",
                byId + "/delete"}) {
            mvc.perform(post(path).with(login("player", "PLAYER")).with(csrf())
                            .param("slug", uniqueSlug()).param("name", "Hijacked"))
                    .andExpect(status().isForbidden());
        }
        assertThat(factionQuery.findById(faction.getId()).orElseThrow().getName()).isEqualTo("Invented Order");
    }

    @Test
    void changingFactionsNeedsALoginAndACsrfToken() throws Exception {
        Faction faction = persist("Invented Order");
        String bySlug = LIST + "/" + faction.getSlug();

        for (String path : new String[] {LIST + "/new", bySlug + "/edit"}) {
            mvc.perform(get(path)).andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/oauth2/authorization/sso"));
        }
        for (String path : new String[] {LIST + "/new", bySlug + "/edit", bySlug + "/delete",
                bySlug + "/history"}) {
            mvc.perform(post(path).with(csrf())).andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/oauth2/authorization/sso"));
            mvc.perform(post(path).with(login("orga", "ORGA"))).andExpect(status().isForbidden());
        }
    }

    @Test
    void aFactionWithActiveOperativesIsNotDeleted() throws Exception {
        Faction faction = persist("Invented Order");
        TestUserProfiles.TestUser alice = users.get("factions-alice");
        Operative operative = operatives.save(faction.getSlug(), operativeQuery.newOperative(faction.getSlug(),
                        alice.profileId()).toBuilder().name("Op-" + UUID.randomUUID().toString().substring(0, 8)).build(),
                alice.caller("PLAYER"));

        mvc.perform(post(LIST + "/" + faction.getSlug() + "/delete").with(login("orga", "ORGA")).with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(content().string(containsString("Faction in use")))
                .andExpect(content().string(containsString("still has active operatives")));
        assertThat(factionQuery.findBySlug(faction.getSlug())).isPresent();

        // Once the operative is retired, the faction can be deleted.
        operatives.retire(faction.getSlug(), operative.getId(), alice.caller("PLAYER"));
        mvc.perform(post(LIST + "/" + faction.getSlug() + "/delete").with(login("orga", "ORGA")).with(csrf()))
                .andExpect(status().isSeeOther());
    }

    @Test
    void aDeletedFactionSelectedInTheSessionFallsBackToTheDefault() throws Exception {
        Faction faction = persist("Invented Order");
        MockHttpSession session = new MockHttpSession();
        mvc.perform(post("/faction").session(session).param("faction", faction.getSlug()))
                .andExpect(status().isSeeOther());
        mvc.perform(get("/operative").session(session))
                .andExpect(content().string(containsString("<option value=\"" + faction.getSlug() + "\" selected>")));

        factions.deleteBySlug(faction.getSlug(), ORGA);

        mvc.perform(get("/operative").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<option value=\"" + HOME + "\" selected>")))
                .andExpect(content().string(not(containsString("value=\"" + faction.getSlug() + "\""))));
        mvc.perform(get(LIST).session(session))
                .andExpect(content().string(containsString("<option value=\"" + HOME + "\" selected>")));
    }

    @Test
    void privilegedUsersAddHistoryEntriesBySlugAndById() throws Exception {
        Faction faction = persist("Invented Order");
        String bySlug = LIST + "/" + faction.getSlug() + "/history";
        String byId = LIST + "/" + faction.getId() + "/history";

        mvc.perform(get(bySlug).with(login("orga", "ORGA")))
                .andExpect(content().string(containsString("Add history entry")))
                .andExpect(content().string(containsString("action=\"" + bySlug + "\"")));
        mvc.perform(post(bySlug).with(login("orga", "ORGA")).with(csrf())
                        .param("type", "secret").param("data", "Secret note by slug"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Secret note by slug")));
        mvc.perform(post(byId).with(login("orga", "ORGA")).with(csrf()).header("HX-Request", "true")
                        .param("type", "private").param("data", "Private note by id"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Private note by id")));

        // Errors keep status 200 for HTMX, which only shows successful answers.
        mvc.perform(post(bySlug).with(login("orga", "ORGA")).with(csrf()).header("HX-Request", "true")
                        .param("type", "secret").param("data", ""))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("alert-danger")));
        mvc.perform(post(byId).with(login("orga", "ORGA")).with(csrf())
                        .param("type", "unknown").param("data", "x"))
                .andExpect(status().isUnprocessableContent());

        mvc.perform(get(byId).with(login("orga", "ORGA")).queryParam("type", "secret")
                        .queryParam("includeDeleted", "true").queryParam("page", "1"))
                .andExpect(content().string(containsString("Secret note by slug")))
                .andExpect(content().string(not(containsString("Private note by id"))));
        mvc.perform(get(bySlug))
                .andExpect(content().string(not(containsString("Secret note by slug"))))
                .andExpect(content().string(not(containsString("Add history entry"))));
        mvc.perform(get(bySlug).queryParam("includeDeleted", "true")).andExpect(status().isForbidden());
        mvc.perform(post(bySlug).with(login("player", "PLAYER")).with(csrf())
                        .param("type", "public").param("data", "Not allowed"))
                .andExpect(status().isForbidden());
    }
}
