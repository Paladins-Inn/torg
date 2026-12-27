/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.security.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.TestSsoRegistration;
import de.paladinsinn.torg.dcis.TestUserProfiles;
import de.paladinsinn.torg.dcis.TestcontainersConfiguration;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The report pages (ADR-020, ADR-021, ADR-043, ADR-053) on the real persistence: hand in, edit, delete, restore, the
 * registration of operatives with and without read access, confirmation across factions, debriefs, and the history.
 * Every report of a test carries a name of its own, and the operatives are created by the test.
 */
@SpringBootTest
@Import({TestcontainersConfiguration.class, TestSsoRegistration.class})
class ReportWebIT {
    private static final String LIST = "/reports";
    private static final String HOME = "delphi-council";
    private static final String OTHER = "other-faction";
    private static final String SEED_REPORT = "70000000-0000-4000-8000-000000000001";
    private static final String DATE = "2026-12-01";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private OperativeCommand operativeCommand;
    @Autowired
    private OperativeQuery operativeQuery;
    @Autowired
    private UserProfileLogin profileLogin;
    @Autowired
    private UserProfileQuery profileQuery;
    @Autowired
    private UserProfileCommand profileCommand;

    private MockMvc mvc;
    private String handler;
    private String stranger;
    private String commander;
    private String orga;
    private String judge;
    private TestUserProfiles.Users users;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        String run = UUID.randomUUID().toString().substring(0, 8);
        handler = "handler" + run;
        stranger = "stranger" + run;
        commander = "commander" + run;
        orga = "orga" + run;
        judge = "judge" + run;
        users = new TestUserProfiles.Users(profileLogin);
        // The commander filter offers the user profiles with the role commander (ADR-056).
        users.withRoles(commander, "COMMANDER");
    }

    /** The web login with the user profile of the user; ownership and command follow its id (ADR-056). */
    private RequestPostProcessor login(final String name, final String... roles) {
        return users.get(name).login(roles);
    }

    private UUID profileOf(final String name) {
        return users.get(name).profileId();
    }

    private Operative operative(final String owner, final String faction, final String name) {
        return operativeCommand.save(faction, operativeQuery.newOperative(faction, profileOf(owner)).toBuilder()
                .name(name).occupation("Spy").description("Invented.").build(), users.get(owner).caller("PLAYER"));
    }

    private static String idOf(final MockHttpServletResponse response) {
        String url = response.getRedirectedUrl();
        return url.substring(url.lastIndexOf('/') + 1);
    }

    private String handIn(final String name, final String note) throws Exception {
        MockHttpServletResponse response = mvc.perform(post(LIST + "/new").with(login(commander, "COMMANDER"))
                        .with(csrf()).param("shownFor", HOME).param("name", name).param("factionSlug", HOME)
                        .param("note", note).param("date", DATE).param("success", "GOOD")
                        .param("historyEntry", ""))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrlPattern(LIST + "/*"))
                .andReturn().getResponse();
        return idOf(response);
    }

    @Test
    void theListNeedsALoginAndShowsTheReportsOfTheCommander() throws Exception {
        mvc.perform(get(LIST)).andExpect(status().is3xxRedirection());

        String name = "Report-" + UUID.randomUUID().toString().substring(0, 8);
        String id = handIn(name, "");

        mvc.perform(get(LIST).with(login(commander, "COMMANDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(name)))
                .andExpect(content().string(containsString("href=\"/reports/" + id + "\"")))
                .andExpect(content().string(containsString("Hand in a report")));
        mvc.perform(get(LIST).with(login(stranger, "PLAYER")).header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(name))))
                .andExpect(content().string(not(containsString("<html"))));
        mvc.perform(get(LIST).with(login(stranger, "PLAYER")))
                .andExpect(content().string(not(containsString("Hand in a report"))));
        // A manager filters by the id of a commander profile that the manager may see (ADR-056).
        TestUserProfiles.publish(profileQuery, profileCommand, users.get(commander));
        mvc.perform(get(LIST).queryParam("from", "2026-12-01").queryParam("to", "2026-12-02")
                        .queryParam("commander", profileOf(commander).toString()).with(login(orga, "ORGA")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(name)))
                .andExpect(content().string(containsString("<option value=\"" + profileOf(commander)
                        + "\" selected>" + commander + "</option>")));
        mvc.perform(get(LIST).queryParam("includeDeleted", "true").with(login(stranger, "PLAYER")))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(name))));
    }

    @Test
    void theCommanderHandsInEditsDeletesAndRestoresAReport() throws Exception {
        String name = "Report-" + UUID.randomUUID().toString().substring(0, 8);
        mvc.perform(get(LIST + "/new").with(login(commander, "COMMANDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"name\"")))
                .andExpect(content().string(containsString("name=\"shownFor\" value=\"" + HOME + "\"")))
                .andExpect(content().string(containsString("type=\"date\"")))
                .andExpect(content().string(containsString("value=\"Created report\"")));
        mvc.perform(get(LIST + "/new").with(login(stranger, "PLAYER"))).andExpect(status().isForbidden());

        String id = handIn(name, "");
        mvc.perform(get(LIST + "/" + id).with(login(commander, "COMMANDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(name)))
                .andExpect(content().string(containsString("Good success")))
                .andExpect(content().string(containsString("href=\"/user-profile/" + profileOf(commander) + "?tab=briefings\"")))
                .andExpect(content().string(containsString("/reports/" + id + "/edit")));

        mvc.perform(get(LIST + "/" + id + "/edit").with(login(commander, "COMMANDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"" + name + "\"")))
                .andExpect(content().string(containsString("name=\"version\"")));
        mvc.perform(post(LIST + "/" + id + "/edit").with(login(commander, "COMMANDER")).with(csrf())
                        .param("name", name + " II").param("factionSlug", HOME).param("note", "").param("date", DATE)
                        .param("success", "OUTSTANDING").param("version", "0").param("historyEntry", "Renamed"))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrl(LIST + "/" + id));
        mvc.perform(post(LIST + "/" + id + "/edit").with(login(commander, "COMMANDER")).with(csrf())
                        .param("name", name).param("factionSlug", HOME).param("note", "").param("date", DATE)
                        .param("success", "GOOD").param("version", "0"))
                .andExpect(status().isConflict())
                .andExpect(content().string(containsString("changed by someone else")));
        mvc.perform(post(LIST + "/" + id + "/edit").with(login(commander, "COMMANDER")).with(csrf())
                        .param("name", " ").param("factionSlug", HOME).param("note", "").param("date", "never")
                        .param("success", "GOOD"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("not a valid date")));
        mvc.perform(get(LIST + "/" + id + "/edit").with(login(stranger, "PLAYER"))).andExpect(Notices.notFound());

        mvc.perform(post(LIST + "/" + id + "/delete").with(login(commander, "COMMANDER")).with(csrf()))
                .andExpect(status().isSeeOther()).andExpect(redirectedUrl(LIST));
        mvc.perform(get(LIST + "/" + id).with(login(commander, "COMMANDER"))).andExpect(Notices.notFound());
        mvc.perform(get(LIST + "/" + id).with(login(orga, "ORGA")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Restore")));
        mvc.perform(get(LIST).queryParam("includeDeleted", "true").with(login(orga, "ORGA")))
                .andExpect(content().string(containsString("/reports/" + id + "/restore")));
        mvc.perform(post(LIST + "/" + id + "/restore").with(login(commander, "COMMANDER")).with(csrf()))
                .andExpect(status().isSeeOther()).andExpect(redirectedUrl(LIST));
        mvc.perform(get(LIST + "/" + id).with(login(commander, "COMMANDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(name + " II")));
        mvc.perform(post(LIST + "/" + id + "/delete").with(login(orga, "ORGA")).with(csrf()))
                .andExpect(status().isSeeOther());
        mvc.perform(post(LIST + "/" + id + "/restore").with(login(orga, "ORGA")).with(csrf()))
                .andExpect(status().isSeeOther()).andExpect(redirectedUrl(LIST + "/" + id));
    }

    @Test
    void aFormFromAnotherSiteOrFactionOrWithoutTokenIsRejected() throws Exception {
        mvc.perform(post(LIST + "/new").with(login(commander, "COMMANDER")).param("shownFor", HOME)
                        .param("name", "x"))
                .andExpect(status().isForbidden());
        mvc.perform(post(LIST + "/new").with(login(commander, "COMMANDER")).with(csrf()).param("shownFor", OTHER)
                        .param("name", "x"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("Faction changed")));
        mvc.perform(post(LIST + "/new").with(login(stranger, "PLAYER")).with(csrf()).param("shownFor", HOME)
                        .param("name", "x").param("factionSlug", HOME).param("date", DATE).param("success", "GOOD"))
                .andExpect(status().isForbidden());
    }

    @Test
    void aHandlerRegistersWithoutReadAccessAndTheCommanderConfirmsAcrossFactionsAndDebriefs() throws Exception {
        Operative own = operative(handler, OTHER, "Own-" + UUID.randomUUID().toString().substring(0, 6));
        Operative second = operative(handler, HOME, "Second-" + UUID.randomUUID().toString().substring(0, 6));
        String id = handIn("Report-" + UUID.randomUUID().toString().substring(0, 8), "");

        mvc.perform(get(LIST + "/" + id).with(login(handler, "PLAYER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Register for a Report")))
                .andExpect(content().string(containsString(own.getName())))
                .andExpect(content().string(not(containsString("href=\"/user-profile/" + profileOf(commander) + "?tab=briefings\""))));

        mvc.perform(post(LIST + "/" + id + "/team").with(login(handler, "PLAYER")).with(csrf())
                        .param("operative", own.getId().toString()))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrl(LIST + "/" + id + "?tab=team"));
        mvc.perform(get(LIST + "/" + id).with(login(handler, "PLAYER")))
                .andExpect(content().string(containsString("/team/" + own.getId() + "/unregister")));

        mvc.perform(get(LIST + "/" + id).queryParam("tab", "team").with(login(commander, "COMMANDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(own.getName())))
                .andExpect(content().string(containsString("Tentative")))
                .andExpect(content().string(containsString("faction mismatch")))
                // decline is the danger style and unregister the neutral one, as on the briefing page
                .andExpect(content().string(containsString("btn btn-sm btn-outline-danger w-100\"><i class=\"bi bi-x-lg")));
        mvc.perform(post(LIST + "/" + id + "/team/" + own.getId() + "/confirm").with(login(commander, "COMMANDER"))
                        .with(csrf()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("must approve explicitly")));
        mvc.perform(post(LIST + "/" + id + "/team/" + own.getId() + "/confirm").with(login(commander, "COMMANDER"))
                        .with(csrf()).param("factionMismatchAcknowledged", "true"))
                .andExpect(status().isSeeOther());
        // the hint belongs to the confirm form: once confirmed, it is gone
        mvc.perform(get(LIST + "/" + id).queryParam("tab", "team").with(login(commander, "COMMANDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("faction mismatch"))));
        mvc.perform(post(LIST + "/" + id + "/team/" + own.getId() + "/debrief").with(login(commander, "COMMANDER"))
                        .with(csrf()).param("description", "Held <b>the</b> line.").param("success", "GOOD"))
                .andExpect(status().isSeeOther());
        mvc.perform(post(LIST + "/" + id + "/team/" + own.getId() + "/debrief").with(login(commander, "COMMANDER"))
                        .with(csrf()).param("description", " ").param("success", "GOOD"))
                .andExpect(status().isUnprocessableContent());

        mvc.perform(get(LIST + "/" + id).queryParam("tab", "team").with(login(handler, "PLAYER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Held &lt;b&gt;the&lt;/b&gt; line.")))
                .andExpect(content().string(containsString("dcis-team-debriefs")))
                .andExpect(content().string(not(containsString("Held <b>the</b> line."))))
                .andExpect(content().string(containsString("Confirmed")))
                .andExpect(content().string(containsString(second.getName())));
        mvc.perform(get(LIST + "/" + id + "/history").with(login(handler, "PLAYER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"dcis-history\"")));

        mvc.perform(post(LIST + "/" + id + "/team/" + own.getId() + "/decline").with(login(commander, "COMMANDER"))
                        .with(csrf()))
                .andExpect(status().isSeeOther());
        mvc.perform(post(LIST + "/" + id + "/team/" + own.getId() + "/unregister").with(login(handler, "PLAYER"))
                        .with(csrf()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("declined the registration")));
        mvc.perform(post(LIST + "/" + id + "/team/" + own.getId() + "/unregister").with(login(commander, "COMMANDER"))
                        .with(csrf()))
                .andExpect(status().isSeeOther());
    }

    @Test
    void theHandlerConfirmsTheRegistrationOfTheCommanderOnTheNarrowPage() throws Exception {
        Operative invited = operative(handler, HOME, "Invited-" + UUID.randomUUID().toString().substring(0, 6));
        Operative refused = operative(handler, HOME, "Refused-" + UUID.randomUUID().toString().substring(0, 6));
        String id = handIn("Report-" + UUID.randomUUID().toString().substring(0, 8), "");
        for (Operative operative : java.util.List.of(invited, refused)) {
            mvc.perform(post(LIST + "/" + id + "/team").with(login(commander, "COMMANDER")).with(csrf())
                            .param("operative", operative.getId().toString()))
                    .andExpect(status().isSeeOther());
        }

        // The handler may not read the report yet: the narrow page offers the consent of the owner.
        mvc.perform(get(LIST + "/" + id).with(login(handler, "PLAYER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("dcis-awaiting-consent")))
                .andExpect(content().string(containsString("/team/" + invited.getId() + "/confirm")));
        mvc.perform(post(LIST + "/" + id + "/team/" + refused.getId() + "/decline").with(login(handler, "PLAYER"))
                        .with(csrf()))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrl(LIST + "/" + id + "?tab=team"));
        mvc.perform(post(LIST + "/" + id + "/team/" + invited.getId() + "/confirm").with(login(handler, "PLAYER"))
                        .with(csrf()))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrl(LIST + "/" + id + "?tab=team"));

        // Both consents are given: the operative is confirmed, and the handler reads the report now.
        mvc.perform(get(LIST + "/" + id).queryParam("tab", "team").with(login(handler, "PLAYER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(invited.getName())))
                .andExpect(content().string(containsString("Confirmed")))
                .andExpect(content().string(containsString("Declined")));
    }

    @Test
    void aStrangerCanNeitherReadNorConfirmNorChangeAReport() throws Exception {
        Operative own = operative(handler, HOME, "Own-" + UUID.randomUUID().toString().substring(0, 6));
        String id = handIn("Report-" + UUID.randomUUID().toString().substring(0, 8), "");

        mvc.perform(get(LIST + "/" + id).with(login(stranger, "PLAYER"))).andExpect(Notices.notFound());
        mvc.perform(get(LIST + "/" + id + "/history").with(login(stranger, "PLAYER")))
                .andExpect(Notices.notFound());
        mvc.perform(post(LIST + "/" + id + "/team/" + own.getId() + "/confirm").with(login(stranger, "PLAYER"))
                        .with(csrf()))
                .andExpect(Notices.notFound());
        mvc.perform(post(LIST + "/" + id + "/team").with(login(stranger, "PLAYER")).with(csrf())
                        .param("operative", own.getId().toString()))
                .andExpect(status().isForbidden());
        mvc.perform(get(LIST + "/" + UUID.randomUUID()).with(login(stranger, "PLAYER")))
                .andExpect(Notices.notFound());
    }

    @Test
    void theSeedReportShowsItsNoteAsTileAndItsTeamAsTilesWithImages() throws Exception {
        mvc.perform(get(LIST + "/" + SEED_REPORT).queryParam("tab", "team").with(login("test-commander",
                        "COMMANDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("SYN Report")))
                .andExpect(content().string(containsString("SYN Rumour")))
                .andExpect(content().string(containsString("dcis-participant-tile")))
                .andExpect(content().string(containsString("Invented performance.")));
        mvc.perform(get(LIST + "/" + SEED_REPORT + "/history").with(login("test-commander", "COMMANDER")))
                .andExpect(status().isOk());
    }

    @Test
    void aCommanderListsAndRestoresHisOwnDeletedReportsOnly() throws Exception {
        String name = "Report-" + UUID.randomUUID().toString().substring(0, 8);
        String id = handIn(name, "");
        String other = "other" + commander;
        mvc.perform(post(LIST + "/" + id + "/delete").with(login(commander, "COMMANDER")).with(csrf()))
                .andExpect(status().isSeeOther());

        mvc.perform(get(LIST).with(login(commander, "COMMANDER")))
                .andExpect(content().string(not(containsString(name))));
        mvc.perform(get(LIST).queryParam("includeDeleted", "true").with(login(commander, "COMMANDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"includeDeleted\"")))
                .andExpect(content().string(containsString(name)))
                .andExpect(content().string(containsString("/reports/" + id + "/restore")));
        mvc.perform(get(LIST).queryParam("includeDeleted", "true").with(login(other, "COMMANDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(name))));
        mvc.perform(get(LIST + "/" + id).with(login(commander, "COMMANDER"))).andExpect(Notices.notFound());

        mvc.perform(post(LIST + "/" + id + "/restore").with(login(other, "COMMANDER")).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(post(LIST + "/" + id + "/restore").with(login(commander, "COMMANDER")).with(csrf()))
                .andExpect(status().isSeeOther()).andExpect(redirectedUrl(LIST));
        mvc.perform(get(LIST).with(login(commander, "COMMANDER")))
                .andExpect(content().string(containsString(name)));
    }

    // ---- commanders are user profiles, ADR-056 ----

    @Test
    void theCommanderFilterRejectsAHiddenProfileLikeAnUnknownOne() throws Exception {
        String name = "Report-" + UUID.randomUUID().toString().substring(0, 8);
        handIn(name, "");
        // The profile of the commander is not publicly visible: an orga may not see it, a judge sees every profile.
        UUID hidden = profileOf(commander);

        String rejected = mvc.perform(get(LIST).queryParam("commander", hidden.toString()).with(login(orga, "ORGA")))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("Invalid filter")))
                .andExpect(content().string(not(containsString(name))))
                .andExpect(content().string(not(containsString(commander))))
                .andReturn().getResponse().getContentAsString();
        String unknown = mvc.perform(get(LIST).queryParam("commander", UUID.randomUUID().toString())
                        .with(login(orga, "ORGA")))
                .andExpect(status().isBadRequest())
                .andReturn().getResponse().getContentAsString();
        mvc.perform(get(LIST).queryParam("commander", "not-a-profile").with(login(orga, "ORGA")))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("Invalid filter")));
        // The answer to a hidden profile tells nothing that the answer to an unknown one does not tell.
        assertThat(errorOf(rejected)).isEqualTo(errorOf(unknown));

        // A reader who may see the profile filters by it: the same request shows the report.
        mvc.perform(get(LIST).queryParam("commander", hidden.toString()).with(login(judge, "JUDGE")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(name)))
                .andExpect(content().string(containsString("<option value=\"" + hidden + "\" selected>" + commander
                        + "</option>")));
        // A commander is no manager: the filter is ignored, whatever it names.
        mvc.perform(get(LIST).queryParam("commander", UUID.randomUUID().toString()).with(login(commander,
                        "COMMANDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(name)))
                .andExpect(content().string(not(containsString("id=\"filter-commander\""))));
    }

    /** The error message of an error page, without the parts that differ per request. */
    private static String errorOf(final String page) {
        return page.substring(page.indexOf("<main"), page.indexOf("</main>"));
    }

    @Test
    void theReportsOfACommanderAreATabOfTheProfileAndOnlyForTheCommanderAndTheManagers() throws Exception {
        String name = "Report-" + UUID.randomUUID().toString().substring(0, 8);
        handIn(name, "");
        String profile = "/user-profile/" + profileOf(commander);
        String page = profile + "?tab=reports";
        String reports = profile + "/reports";

        mvc.perform(get("/user-profile/me").with(login(commander, "COMMANDER")))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrl(profile));
        // The Reports tab of the shared profile page in the DCIS layout (ADR-064): its loader loads the reports.
        mvc.perform(get(page).with(login(commander, "COMMANDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(commander)))
                .andExpect(content().string(containsString("id=\"torg-up-tab-reports\"")))
                .andExpect(content().string(containsString("hx-get=\"" + profile + "/tabs/reports\"")))
                // the page links the icon of the brand or an empty one: the browser asks for no /favicon.ico
                .andExpect(content().string(containsString("rel=\"icon\"")));
        mvc.perform(get(profile + "/tabs/reports").with(login(commander, "COMMANDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("hx-get=\"" + reports + "\"")));
        mvc.perform(get(reports).with(login(commander, "COMMANDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(name)))
                // the shared pager shows the summary; one page needs no navigation
                .andExpect(content().string(containsString("torg-pager")))
                .andExpect(content().string(containsString("Page 1 of 1")));
        mvc.perform(get(reports).with(login(orga, "ORGA")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(name)));
        // Another commander, no manager, may not read the reports; they answer like an unknown profile, and the user
        // name in the token changes nothing.
        String other = "other" + commander;
        mvc.perform(get(reports).with(login(other, "COMMANDER")))
                .andExpect(Notices.notFound())
                .andExpect(content().string(not(containsString(name))));
        mvc.perform(get(page).with(login(other, "COMMANDER")))
                .andExpect(content().string(not(containsString("dcis-tab-reports"))));
        mvc.perform(get(reports).with(oidcLogin().idToken(token -> token.subject("sub-impostor")
                        .claim("preferred_username", commander))
                        .authorities(new org.springframework.security.core.authority.SimpleGrantedAuthority(
                                "ROLE_COMMANDER"))))
                .andExpect(Notices.notFound())
                .andExpect(content().string(not(containsString(name))));
        // A login without user profile has no profile of its own: the shared page of torg-security leads to the login.
        mvc.perform(get("/user-profile/me").with(oidcLogin().idToken(token -> token.subject("sub-" + other)
                        .claim("preferred_username", other))
                        .authorities(new org.springframework.security.core.authority.SimpleGrantedAuthority(
                                "ROLE_COMMANDER"))))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/oauth2/authorization/sso?returnTo=%2Fuser-profile%2Fme"));
        // An unknown profile has no reports.
        mvc.perform(get("/user-profile/" + UUID.randomUUID() + "/reports").with(login(orga, "ORGA")))
                .andExpect(Notices.notFound());
        mvc.perform(get("/user-profile/" + commander + "/reports").with(login(orga, "ORGA")))
                .andExpect(Notices.notFound());
    }
}
