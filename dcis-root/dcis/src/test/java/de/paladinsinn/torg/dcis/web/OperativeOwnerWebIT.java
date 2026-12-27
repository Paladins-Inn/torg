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
import de.paladinsinn.torg.dcis.application.port.in.FactionCommand;
import de.paladinsinn.torg.dcis.application.port.in.FactionNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The owner and the version of operatives and factions in the UI (ADR-041, to-do 37): ORGA, JUDGE, and ADMIN
 * assign every operative to another owner, managers see the owner, a frozen operative takes manual history entries of ADMIN,
 * JUDGE, and ORGA only, the forms carry the version hidden and an older one leads to the page "Changed by another
 * user", and the Operatives tab of a user profile. All users and data are synthetic.
 */
@SpringBootTest
@Import({TestcontainersConfiguration.class, TestSsoRegistration.class})
class OperativeOwnerWebIT {
    private static final String OPERATIVE = "/operative/";
    private static final String FACTION = "delphi-council";
    private static final OperativeCaller SYSTEM_ORGA = new OperativeCaller("orga", Set.of("ORGA"));

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private OperativeCommand command;
    @Autowired
    private OperativeQuery query;
    @Autowired
    private FactionCommand factions;
    @Autowired
    private UserProfileLogin profileLogin;
    @Autowired
    private JdbcTemplate jdbc;

    private MockMvc mvc;
    private TestUserProfiles.Users users;
    private final List<String> createdFactions = new ArrayList<>();
    private String run;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        users = new TestUserProfiles.Users(profileLogin);
        run = UUID.randomUUID().toString().substring(0, 8);
    }

    @AfterEach
    void deleteCreatedFactions() {
        for (String slug : createdFactions) {
            try {
                factions.deleteBySlug(slug, SYSTEM_ORGA);
            } catch (FactionNotFoundException alreadyDeleted) {
                // nothing left to clean up
            }
        }
    }

    private TestUser user(final String name) {
        return users.get(name + run);
    }

    private RequestPostProcessor login(final String name, final String... roles) {
        return user(name).login(roles);
    }

    private Operative persist(final String owner) {
        return command.save(FACTION, query.newOperative(FACTION, user(owner).profileId()).toBuilder()
                .name("Op-" + UUID.randomUUID().toString().substring(0, 8)).build(), user(owner).caller("HANDLER"));
    }

    /** An operative that nobody owns and that is active again, for example one deleted before the present rule. */
    private Operative ownerless() {
        Operative operative = persist("alice");
        command.pseudonymize(FACTION, operative.getId(), user("judge").caller("JUDGE"));
        jdbc.update("update dcis_operative set owner_profile_id = null where id = ?", operative.getId());
        return command.reactivate(FACTION, operative.getId(), user("judge").caller("JUDGE"));
    }

    @Test
    void judgesAssignAHandlerAsNewOwnerOnAPageOfItsOwn() throws Exception {
        TestUser carol = users.withRoles("carol" + run, "HANDLER");
        Operative operative = ownerless();
        String url = OPERATIVE + operative.getId() + "/owner";

        mvc.perform(get(OPERATIVE + operative.getId()).with(login("judge", "JUDGE")))
                .andExpect(content().string(containsString("href=\"" + url + "\"")))
                .andExpect(content().string(containsString("Assign owner")));
        mvc.perform(get(url).with(login("judge", "JUDGE")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Assign a new owner")))
                .andExpect(content().string(containsString("value=\"" + carol.profileId() + "\"")))
                .andExpect(content().string(containsString("value=\"Assigned operative to a new owner\"")));

        mvc.perform(post(url).with(login("admin", "ADMIN")).with(csrf())
                        .param("owner", carol.profileId().toString()).param("historyEntry", ""))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrl(OPERATIVE + operative.getId()));

        assertThat(query.findById(operative.getId()).orElseThrow().getOwner()).isEqualTo(carol.profileId());
        // The judge sees the new owner and may assign the operative again.
        mvc.perform(get(OPERATIVE + operative.getId()).with(login("judge", "JUDGE")))
                .andExpect(content().string(containsString(carol.userName())))
                .andExpect(content().string(containsString("href=\"" + url + "\"")));
        mvc.perform(get(url).with(login("judge", "JUDGE"))).andExpect(status().isOk());
    }

    @Test
    void orgaAssignsADeletedOperativeOfAnotherHandler() throws Exception {
        TestUser carol = users.withRoles("carol" + run, "HANDLER");
        Operative operative = persist("alice");
        command.pseudonymize(FACTION, operative.getId(), user("alice").caller("HANDLER"));
        String url = OPERATIVE + operative.getId() + "/owner";

        mvc.perform(get(OPERATIVE + operative.getId()).with(login("orga", "ORGA")))
                .andExpect(content().string(containsString("href=\"" + url + "\"")))
                .andExpect(content().string(containsString(user("alice").userName())));
        // Every active handler is a candidate, although the profile is not publicly visible.
        mvc.perform(get(url).with(login("orga", "ORGA"))).andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"" + carol.profileId() + "\"")));
        mvc.perform(post(url).with(login("orga", "ORGA")).with(csrf()).param("owner", carol.profileId().toString()))
                .andExpect(status().isSeeOther());

        Operative assigned = query.findById(operative.getId()).orElseThrow();
        assertThat(assigned.getOwner()).isEqualTo(carol.profileId());
        assertThat(assigned.isFrozen()).as("stays deleted").isTrue();
        // The UUIDs of the owners lead the managers to the search of the profile list; the new owner reads them only.
        String history = OPERATIVE + operative.getId() + "/history";
        String link = "href=\"/user-profile?text=" + carol.profileId() + "\"";
        mvc.perform(get(history).with(login("orga", "ORGA"))).andExpect(content().string(containsString(link)));
        mvc.perform(get(history).with(carol.login("HANDLER")))
                .andExpect(content().string(containsString(carol.profileId().toString())))
                .andExpect(content().string(not(containsString(link))));
        for (RequestPostProcessor other : List.of(login("alice", "HANDLER"), login("bob", "HANDLER"))) {
            mvc.perform(get(history).with(other))
                    .andExpect(content().string(containsString("Assigned operative to a new owner")))
                    .andExpect(content().string(not(containsString(carol.profileId().toString()))));
        }
        mvc.perform(get("/user-profile").queryParam("text", carol.profileId().toString())
                        .with(login("orga", "ORGA"))).andExpect(status().isOk())
                .andExpect(content().string(containsString(carol.userName())))
                .andExpect(content().string(not(containsString("href=\"/user-profile/" + carol.profileId()))));
    }

    @Test
    void theHistoryTabHidesPrivateEntriesAndCreatorsFromBeforeTheAssignment() throws Exception {
        TestUser carol = users.withRoles("carol" + run, "HANDLER");
        Operative operative = persist("alice");
        String history = OPERATIVE + operative.getId() + "/history";
        mvc.perform(post(history).with(login("alice", "HANDLER")).with(csrf()).param("type", "private")
                .param("data", "Private note of the first owner")).andExpect(status().isOk());
        mvc.perform(post(OPERATIVE + operative.getId() + "/owner").with(login("orga", "ORGA")).with(csrf())
                .param("owner", carol.profileId().toString())).andExpect(status().isSeeOther());

        mvc.perform(get(history).with(carol.login("HANDLER")))
                .andExpect(content().string(containsString("Created operative")))
                .andExpect(content().string(containsString("Changed owner: from ")))
                .andExpect(content().string(not(containsString("Private note of the first owner"))))
                .andExpect(content().string(not(containsString(user("alice").userName()))));
        mvc.perform(get(history).with(login("orga", "ORGA")))
                .andExpect(content().string(containsString("Private note of the first owner")))
                .andExpect(content().string(containsString(user("alice").userName())));
    }

    @Test
    void noPlayerSeesTheActionOrThePage() throws Exception {
        for (Operative operative : List.of(persist("alice"), ownerless())) {
            String url = OPERATIVE + operative.getId() + "/owner";
            for (String player : new String[] {"alice", "bob"}) {
                mvc.perform(get(OPERATIVE + operative.getId()).with(login(player, "HANDLER")))
                        .andExpect(content().string(not(containsString("href=\"" + url + "\""))));
                mvc.perform(get(url).with(login(player, "HANDLER"))).andExpect(status().isForbidden());
                mvc.perform(post(url).with(login(player, "HANDLER")).with(csrf())
                                .param("owner", user("bob").profileId().toString()))
                        .andExpect(status().isForbidden())
                        .andExpect(content().string(containsString("Access denied")));
            }
            mvc.perform(get(url)).andExpect(status().is3xxRedirection());
            mvc.perform(post(url).with(csrf()).param("owner", user("bob").profileId().toString()))
                    .andExpect(Notices.loginRequired());
            assertThat(query.findById(operative.getId()).orElseThrow().getOwner()).isEqualTo(operative.getOwner());
        }
        mvc.perform(get(OPERATIVE + UUID.randomUUID() + "/owner").with(login("judge", "JUDGE")))
                .andExpect(status().is3xxRedirection());
    }

    /** Role, state, and the outcome of delete, reactivate, change, and assign: ok, denied, frozen, or login. */
    @ParameterizedTest(name = "{0} on {1}: delete={2}, reactivate={3}, change={4}, assign={5}")
    @CsvSource({
            "owner,     active,  ok,     ok,     ok,     denied",
            "owner,     retired, ok,     ok,     ok,     denied",
            "owner,     deleted, frozen, ok,     frozen, denied",
            "player,    active,  denied, denied, denied, denied",
            "player,    retired, denied, denied, denied, denied",
            "player,    deleted, denied, denied, denied, denied",
            "commander, active,  denied, denied, denied, denied",
            "commander, deleted, denied, denied, denied, denied",
            "orga,      active,  denied, denied, ok,     ok",
            "orga,      retired, denied, denied, ok,     ok",
            "orga,      deleted, denied, denied, frozen, ok",
            "judge,     active,  ok,     ok,     denied, ok",
            "judge,     retired, ok,     ok,     denied, ok",
            "judge,     deleted, frozen, ok,     denied, ok",
            "admin,     active,  ok,     ok,     ok,     ok",
            "admin,     retired, ok,     ok,     ok,     ok",
            "admin,     deleted, frozen, ok,     frozen, ok",
            "anonymous, active,  login,  login,  login,  login",
            "anonymous, deleted, login,  login,  login,  login"})
    void theRoleAndTheStateDecide(final String role, final String state, final String delete, final String reactivate,
                                  final String change, final String assign) throws Exception {
        UUID target = "player".equals(role) ? user("player").profileId()
                : users.withRoles("carol" + run, "HANDLER").profileId();

        assertThat(outcome(role, stored(state), "/pseudonymize", null)).as("delete").isEqualTo(delete);
        assertThat(outcome(role, stored(state), "/reactivate", null)).as("reactivate").isEqualTo(reactivate);
        assertThat(outcome(role, stored(state), "/edit", target)).as("change").isEqualTo(change);
        assertThat(outcome(role, stored(state), "/owner", target)).as("assign").isEqualTo(assign);
    }

    private Operative stored(final String state) {
        Operative operative = persist("alice");
        OperativeCaller owner = user("alice").caller("HANDLER");
        return switch (state) {
            case "retired" -> command.retire(FACTION, operative.getId(), owner);
            case "deleted" -> command.pseudonymize(FACTION, operative.getId(), owner);
            default -> operative;
        };
    }

    private String outcome(final String role, final Operative operative, final String action, final UUID owner)
            throws Exception {
        String url = OPERATIVE + operative.getId();
        var request = post(url + action).with(csrf()).param("name", "Syn-" + UUID.randomUUID().toString()
                .substring(0, 8)).param("cosm", "core-earth");
        if (owner != null) {
            request.param("owner", owner.toString());
        }
        if (!"anonymous".equals(role)) {
            request.with(switch (role) {
                case "owner" -> login("alice", "HANDLER");
                case "player" -> login("player", "HANDLER");
                default -> login(role, role.toUpperCase(java.util.Locale.ROOT));
            });
        }
        var response = mvc.perform(request).andReturn().getResponse();
        return switch (response.getStatus()) {
            case 303 -> url.equals(response.getRedirectedUrl()) ? "ok"
                    : "/?notice=login-required".equals(response.getRedirectedUrl()) ? "login"
                    : response.getRedirectedUrl();
            case 403 -> "denied";
            case 409 -> "frozen";
            default -> "status " + response.getStatus();
        };
    }

    @Test
    void aMissingOrUnknownOwnerShowsTheErrorAtTheField() throws Exception {
        Operative operative = ownerless();
        String url = OPERATIVE + operative.getId() + "/owner";

        for (String owner : new String[] {"", "not-a-uuid"}) {
            mvc.perform(post(url).with(login("judge", "JUDGE")).with(csrf()).param("owner", owner)
                            .param("historyEntry", "Kept text"))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(content().string(containsString("id=\"f-owner-error\"")))
                    .andExpect(content().string(containsString("aria-invalid=\"true\"")))
                    .andExpect(content().string(containsString("value=\"Kept text\"")));
        }
        mvc.perform(post(url).with(login("judge", "JUDGE")).with(csrf())
                        .param("owner", UUID.randomUUID().toString()).param("historyEntry", "x".repeat(5001)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("no known user profile")));
        // A valid owner with a text that is too long: the error is no error of the owner field.
        mvc.perform(post(url).with(login("judge", "JUDGE")).with(csrf())
                        .param("owner", users.withRoles("erin" + run, "HANDLER").profileId().toString())
                        .param("historyEntry", "x".repeat(5001)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(not(containsString("id=\"f-owner-error\""))));
        assertThat(query.findById(operative.getId()).orElseThrow().getOwner()).isNull();
    }

    @Test
    void judgesSeeTheOwnerOnTheDetailPage() throws Exception {
        Operative operative = persist("alice");

        mvc.perform(get(OPERATIVE + operative.getId()).with(login("judge", "JUDGE")))
                .andExpect(content().string(containsString(user("alice").userName())));
        mvc.perform(get(OPERATIVE + operative.getId()).with(login("bob", "HANDLER")))
                .andExpect(content().string(not(containsString(user("alice").userName()))));
    }

    @Test
    void aFrozenOperativeTakesManualEntriesOfAdminsJudgesAndOrgaOnly() throws Exception {
        Operative operative = persist("alice");
        command.pseudonymize(FACTION, operative.getId(), user("alice").caller("HANDLER"));
        String history = OPERATIVE + operative.getId() + "/history";

        mvc.perform(get(history).with(login("bob", "HANDLER")))
                .andExpect(content().string(not(containsString("dcis-history-add"))));
        mvc.perform(get(history).with(login("orga", "ORGA")))
                .andExpect(content().string(containsString("dcis-history-add")));
        mvc.perform(post(history).with(login("bob", "HANDLER")).with(csrf()).param("type", "public")
                .param("data", "Not allowed")).andExpect(status().isConflict());
        mvc.perform(post(history).with(login("orga", "ORGA")).with(csrf()).param("type", "secret")
                        .param("data", "Orga note on a frozen operative"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Orga note on a frozen operative")));
    }

    @Test
    void theOperativeFormCarriesTheVersionAndRefusesAnOlderOne() throws Exception {
        Operative operative = persist("alice");
        String edit = OPERATIVE + operative.getId() + "/edit";
        String version = operative.getVersion().toString();

        mvc.perform(get(edit).with(login("alice", "HANDLER")))
                .andExpect(content().string(containsString("name=\"version\" value=\"" + version + "\"")));
        // Another user changes the operative after the form was opened.
        command.save(FACTION, query.findById(operative.getId()).orElseThrow().toBuilder().occupation("Changed")
                .version(null).build(), SYSTEM_ORGA);

        mvc.perform(multipart(edit).with(login("alice", "HANDLER")).with(csrf()).param("name", operative.getName())
                        .param("cosm", "core-earth").param("version", version))
                .andExpect(status().isConflict())
                .andExpect(content().string(containsString("Changed by another user")));
        // A malformed version counts as none: the state the use case reads decides.
        mvc.perform(multipart(edit).with(login("alice", "HANDLER")).with(csrf()).param("name", operative.getName())
                        .param("cosm", "core-earth").param("version", "x"))
                .andExpect(status().isSeeOther());
    }

    @Test
    void theFactionFormCarriesTheVersionAndRefusesAnOlderOne() throws Exception {
        String slug = "test-" + run;
        createdFactions.add(slug);
        Faction faction = factions.create(Faction.builder().slug(slug).name("Invented Lock").cosm("core-earth")
                .build(), SYSTEM_ORGA);
        String edit = "/factions/" + slug + "/edit";
        String version = faction.getVersion().toString();

        mvc.perform(get(edit).with(login("orga", "ORGA")))
                .andExpect(content().string(containsString("name=\"version\" value=\"" + version + "\"")));
        factions.updateBySlug(slug, "Invented Other", null, null, null, SYSTEM_ORGA);

        mvc.perform(post(edit).with(login("orga", "ORGA")).with(csrf()).param("name", "Invented Stale")
                        .param("version", version))
                .andExpect(status().isConflict())
                .andExpect(content().string(containsString("Changed by another user")));
        mvc.perform(post("/factions/" + faction.getId() + "/edit").with(login("orga", "ORGA")).with(csrf())
                        .param("name", "Invented Stale").param("version", version))
                .andExpect(status().isConflict());
        mvc.perform(post(edit).with(login("orga", "ORGA")).with(csrf()).param("name", "Invented Fresh")
                        .param("version", "x"))
                .andExpect(status().isSeeOther());
    }

    @Test
    void theOperativesTabOfAUserProfileAlsoOpensByItsFormerName() throws Exception {
        TestUser handler = users.withRoles("handler" + run, "HANDLER");
        String profile = "/user-profile/" + handler.profileId();

        // The former name leads to the Operatives tab of the shared profile page of torg-security (ADR-064).
        mvc.perform(get(profile).queryParam("tab", "handler").with(login("judge", "JUDGE")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(profile + "?tab=operatives"));
        mvc.perform(get(profile).queryParam("tab", "operatives").with(login("judge", "JUDGE")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"torg-up-tab-operatives\"")))
                .andExpect(content().string(containsString("id=\"torg-up-pane-operatives\"")))
                .andExpect(content().string(containsString("hx-trigger=\"load\"")))
                .andExpect(content().string(containsString(">Operatives</button>")));
    }
}
