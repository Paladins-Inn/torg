/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.dcis.TestSsoRegistration;
import de.paladinsinn.torg.dcis.TestUserProfiles;
import de.paladinsinn.torg.dcis.TestcontainersConfiguration;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The pages of the notes to operatives (ADR-020, ADR-021, ADR-043, ADR-053) on the real persistence: visibility by
 * faction, the internal note for managers, create, edit, assign, delete, restore, the Reports tab, and the history.
 */
@SpringBootTest
@Import({TestcontainersConfiguration.class, TestSsoRegistration.class})
class NoteWebIT {
    private static final String LIST = "/notes-to-operatives";
    private static final String HOME = "delphi-council";
    private static final String OTHER = "other-faction";
    private static final String SEED_NOTE = "60000000-0000-4000-8000-000000000001";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private OperativeCommand operativeCommand;
    @Autowired
    private OperativeQuery operativeQuery;
    @Autowired
    private UserProfileLogin profileLogin;
    @Autowired
    private JdbcTemplate jdbc;

    private final List<UUID> reportIds = new ArrayList<>();

    private MockMvc mvc;
    private String handler;
    private TestUserProfiles.Users users;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        handler = "handler" + UUID.randomUUID().toString().substring(0, 8);
        users = new TestUserProfiles.Users(profileLogin);
    }

    /** The web login with the user profile of the user (ADR-056). */
    // The database is shared with the other tests: a report of this test lies in the time window of the synthetic
    // decision points, so it must not outlive the test (DecisionPointUiIT counts the rows of that window).
    @AfterEach
    void removeTestData() {
        for (UUID report : reportIds) {
            jdbc.update("DELETE FROM history_entry WHERE owner_id = ?", report);
            jdbc.update("DELETE FROM dcis_report WHERE id = ?", report);
        }
        reportIds.clear();
    }

    private RequestPostProcessor login(final String name, final String... roles) {
        return users.get(name).login(roles);
    }

    private static String idOf(final MockHttpServletResponse response) {
        String url = response.getRedirectedUrl();
        return url.substring(url.lastIndexOf('/') + 1);
    }

    private String create(final String name, final String faction) throws Exception {
        return idOf(mvc.perform(post(LIST + "/new").with(login("notes-orga", "ORGA")).with(csrf())
                        .param("name", name).param("factions", faction).param("description", "Heard <i>at</i> docks")
                        .param("internalNote", "Secret plan").param("publishDate", "2026-01-01")
                        .param("start", "2026-01-01").param("period", "P2W").param("historyEntry", ""))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrlPattern(LIST + "/*"))
                .andReturn().getResponse());
    }

    @Test
    void theOrgaCreatesEditsAssignsDeletesAndRestoresANote() throws Exception {
        String shown = "2026-01-01T00:00:00Z";
        String name = "Rumour-" + UUID.randomUUID().toString().substring(0, 8);
        mvc.perform(get(LIST + "/new").with(login("notes-orga", "ORGA")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"factions\"")))
                .andExpect(content().string(containsString("value=\"P1M\"")))
                .andExpect(content().string(containsString("value=\"Created note to operatives\"")));
        mvc.perform(get(LIST + "/new").with(login("notes-someone", "COMMANDER"))).andExpect(status().isForbidden());

        String id = create(name, HOME);
        mvc.perform(get(LIST + "/" + id).with(login("notes-orga", "ORGA")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Heard &lt;i&gt;at&lt;/i&gt; docks")))
                .andExpect(content().string(containsString("Secret plan")))
                .andExpect(content().string(containsString("<code>P14D</code>")))
                .andExpect(content().string(containsString("/notes-to-operatives/" + id + "/factions")));

        mvc.perform(get(LIST + "/" + id + "/edit").with(login("notes-orga", "ORGA")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"" + name + "\"")))
                .andExpect(content().string(containsString("name=\"shownPublishDate\" value=\"" + shown + "\"")))
                .andExpect(content().string(not(containsString("name=\"version\""))));
        // A note whose publish date somebody else changed is not published or withdrawn unseen.
        mvc.perform(post(LIST + "/" + id + "/edit").with(login("notes-orga", "ORGA")).with(csrf())
                        .param("name", name + " II").param("factions", HOME).param("factions", OTHER)
                        .param("description", "Changed").param("internalNote", "").param("publishDate", "2026-01-01")
                        .param("start", "2026-01-01").param("period", "P1M").param("shownPublishDate", shown)
                        .param("historyEntry", "Changed"))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrl(LIST + "/" + id));
        mvc.perform(post(LIST + "/" + id + "/edit").with(login("notes-orga", "ORGA")).with(csrf())
                        .param("name", name).param("factions", HOME).param("description", "x")
                        .param("publishDate", "2026-01-01").param("start", "2026-01-01")
                        .param("period", "P1M").param("shownPublishDate", "2026-01-02T00:00:00Z"))
                .andExpect(status().isConflict());
        mvc.perform(post(LIST + "/" + id + "/edit").with(login("notes-orga", "ORGA")).with(csrf())
                        .param("name", name).param("factions", HOME).param("description", "x")
                        .param("publishDate", "2026-01-01").param("start", "2026-01-01")
                        .param("period", "monthly"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("ISO 8601")));

        mvc.perform(post(LIST + "/" + id + "/factions").with(login("notes-orga", "ORGA")).with(csrf())
                        .param("factions", "not a faction"))
                .andExpect(status().isUnprocessableContent());
        mvc.perform(post(LIST + "/" + id + "/delete").with(login("notes-orga", "ORGA")).with(csrf()))
                .andExpect(status().isSeeOther()).andExpect(redirectedUrl(LIST));
        mvc.perform(get(LIST + "/" + id).with(login("notes-orga", "ORGA")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Restore")));
        mvc.perform(post(LIST + "/" + id + "/restore").with(login("notes-orga", "ORGA")).with(csrf()))
                .andExpect(status().isSeeOther()).andExpect(redirectedUrl(LIST + "/" + id));
        mvc.perform(get(LIST).queryParam("q", name).queryParam("includeDeleted", "true").with(login("notes-orga", "ORGA")))
                .andExpect(content().string(containsString(name)));
        mvc.perform(get(LIST + "/" + id + "/history").with(login("notes-orga", "ORGA")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"dcis-history\"")));
    }

    @Test
    void aNoteIsVisibleToTheHandlersOfItsFactionsOnlyAndWithoutInternalNote() throws Exception {
        String name = "Rumour-" + UUID.randomUUID().toString().substring(0, 8);
        operativeCommand.save(HOME, operativeQuery.newOperative(HOME, users.get(handler).profileId()).toBuilder()
                .name("Op-" + handler).build(), users.get(handler).caller("PLAYER"));
        String id = create(name, OTHER);

        mvc.perform(get(LIST + "/" + id).with(login(handler, "PLAYER"))).andExpect(Notices.notFound());
        mvc.perform(get(LIST + "/" + id + "/reports").with(login(handler, "PLAYER")))
                .andExpect(Notices.notFound());

        mvc.perform(post(LIST + "/" + id + "/factions").with(login("notes-orga", "ORGA")).with(csrf())
                        .param("factions", HOME))
                .andExpect(status().isSeeOther());
        mvc.perform(get(LIST + "/" + id).with(login(handler, "PLAYER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(name)))
                .andExpect(content().string(not(containsString("Secret plan"))))
                .andExpect(content().string(not(containsString("/edit"))));
        mvc.perform(get(LIST).with(login(handler, "PLAYER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(name)))
                .andExpect(content().string(not(containsString("Create a note"))));
        mvc.perform(get(LIST + "/" + id + "/edit").with(login(handler, "PLAYER"))).andExpect(status().isForbidden());
        mvc.perform(post(LIST + "/" + id + "/delete").with(login(handler, "PLAYER")).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(get(LIST).with(login("nobody" + handler, "PLAYER"))).andExpect(status().isForbidden());
        mvc.perform(get(LIST + "/" + UUID.randomUUID()).with(login("notes-orga", "ORGA")))
                .andExpect(Notices.notFound());
    }

    @Test
    void theReportsTabListsTheReportsOfTheNoteAsTilesWithoutImage() throws Exception {
        mvc.perform(get(LIST + "/" + SEED_NOTE + "/reports").with(login("notes-orga", "ORGA")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("SYN Report")))
                .andExpect(content().string(containsString("dcis-activity-report")))
                .andExpect(content().string(not(containsString("<html"))));
        mvc.perform(get(LIST + "/" + SEED_NOTE).with(login("notes-orga", "ORGA")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("hx-get=\"/notes-to-operatives/" + SEED_NOTE + "/reports\"")))
                .andExpect(content().string(containsString("Invented internal note.")));
        mvc.perform(get(LIST + "/" + SEED_NOTE + "/reports").queryParam("page", "9").with(login("notes-orga", "ORGA")))
                .andExpect(status().isOk());
    }

    @Test
    void theReportsTabListsDeletedReportsOfTheCommanderOnly() throws Exception {
        String commander = "commander" + UUID.randomUUID().toString().substring(0, 8);
        String name = "Report-" + UUID.randomUUID().toString().substring(0, 8);
        String reportId = idOf(mvc.perform(post("/reports/new").with(login(commander, "COMMANDER")).with(csrf())
                        .param("shownFor", HOME).param("name", name).param("factionSlug", HOME)
                        // The seed note is active in January 2026 only; a report answers a note on an active day.
                        .param("note", SEED_NOTE).param("date", "2026-01-15").param("success", "GOOD"))
                .andExpect(status().isSeeOther()).andReturn().getResponse());
        reportIds.add(UUID.fromString(reportId));
        mvc.perform(post("/reports/" + reportId + "/delete").with(login(commander, "COMMANDER")).with(csrf()))
                .andExpect(status().isSeeOther());
        String url = LIST + "/" + SEED_NOTE + "/reports";

        mvc.perform(get(url).with(login(commander, "COMMANDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(name))))
                .andExpect(content().string(containsString("note-reports-deleted")));
        mvc.perform(get(url).queryParam("includeDeleted", "true").with(login(commander, "COMMANDER")))
                .andExpect(content().string(containsString(name)))
                .andExpect(content().string(containsString("/reports/" + reportId + "/restore")));
        mvc.perform(get(url).queryParam("includeDeleted", "true")
                        .with(login("other" + commander, "COMMANDER")))
                .andExpect(content().string(not(containsString(name))));
        mvc.perform(get(url).queryParam("includeDeleted", "true").with(login("notes-orga", "ORGA")))
                .andExpect(content().string(containsString(name)));
        mvc.perform(get(url).queryParam("includeDeleted", "true").with(login(handler, "PLAYER")))
                .andExpect(Notices.notFound());

        mvc.perform(post("/reports/" + reportId + "/restore").with(login(commander, "COMMANDER")).with(csrf()))
                .andExpect(status().isSeeOther());
        mvc.perform(get(url).with(login(commander, "COMMANDER")))
                .andExpect(content().string(containsString(name)));
    }
}
