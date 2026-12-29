/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import de.paladinsinn.torg.dcis.SharedTestProfiles;
import de.paladinsinn.torg.dcis.TestSsoRegistration;
import de.paladinsinn.torg.dcis.TestcontainersConfiguration;
import de.paladinsinn.torg.dcis.application.port.out.ArbitrationPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationBlock;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationParty;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationPartyRole;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The arbitration pages end to end (ADR-060): a party, the orga who started an arbitration, a judge, the preceding
 * judge, an admin, and a stranger, each with the pages and actions of the role. The profiles and arbitrations are
 * synthetic; the test removes them, their history, and every arbitration that it started through the pages. The
 * context is the one of {@code UserProfileWebIT} (ADR-050).
 */
@SpringBootTest
@Import({TestcontainersConfiguration.class, TestSsoRegistration.class})
class ArbitrationWebIT {
    private static final String ISSUER = "https://sso.example.invalid/realms/syn";
    private static final Clock CLOCK = Clock.systemUTC();
    private static final String LIST = "/arbitrations";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private ArbitrationPersistencePort arbitrations;
    @Autowired
    private de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort history;
    @Autowired
    private UserProfilePersistencePort profiles;
    @Autowired
    private de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort sharedProfiles;
    @Autowired
    private JdbcTemplate jdbc;

    private MockMvc mvc;
    private final List<UUID> profileIds = new ArrayList<>();
    private final List<UUID> arbitrationIds = new ArrayList<>();

    private UserProfile claimant;
    private UserProfile respondent;
    private UserProfile orga;
    private UserProfile judge;
    private UserProfile otherJudge;
    private UserProfile admin;
    private UserProfile stranger;
    private UUID id;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        claimant = profile("claimant", EnumSet.of(UserRole.HANDLER));
        respondent = profile("respondent", EnumSet.of(UserRole.HANDLER, UserRole.JUDGE));
        orga = profile("orga", EnumSet.of(UserRole.HANDLER, UserRole.ORGA));
        judge = profile("judge", EnumSet.of(UserRole.HANDLER, UserRole.JUDGE));
        otherJudge = profile("other-judge", EnumSet.of(UserRole.HANDLER, UserRole.JUDGE));
        admin = profile("admin", EnumSet.of(UserRole.HANDLER, UserRole.ADMIN));
        stranger = profile("stranger", EnumSet.of(UserRole.HANDLER));
        id = arbitration("SYN Web Arbitration " + UUID.randomUUID());
    }

    @AfterEach
    void removeTestData() {
        for (UUID started : jdbc.queryForList("SELECT id FROM dcis_arbitration WHERE subject_id = ANY(?::uuid[])",
                UUID.class, (Object) arbitrationIds.stream().map(UUID::toString).toArray(String[]::new))) {
            arbitrationIds.add(started);
        }
        for (UUID arbitration : arbitrationIds) {
            jdbc.update("DELETE FROM history_entry WHERE owner_id = ?", arbitration);
            jdbc.update("DELETE FROM dcis_arbitration WHERE id = ?", arbitration);
        }
        for (UUID profile : profileIds) {
            jdbc.update("DELETE FROM history_entry WHERE owner_id = ? OR creator_profile_id = ?", profile, profile);
            jdbc.update("DELETE FROM torg_user_profile WHERE id = ?", profile);
        }
    }

    private UserProfile profile(final String name, final Set<UserRole> roles) {
        String unique = name + "-" + UUID.randomUUID();
        UserProfile created = UserProfile.newFor(ISSUER, "sub-" + unique, "syn-arb-" + unique, "SYN Arb " + name,
                null, roles, CLOCK);
        UserProfile saved = SharedTestProfiles.store(sharedProfiles, profiles, created);
        profileIds.add(saved.getId());
        return saved;
    }

    private UUID arbitration(final String name) {
        UUID created = UUID.randomUUID();
        arbitrationIds.add(created);
        OffsetDateTime now = OffsetDateTime.now(CLOCK);
        arbitrations.save(Arbitration.builder().id(created).created(now).modified(now).name(name)
                        .subject(ArbitrationSubject.debrief(UUID.randomUUID())).claim("Synthetic claim.")
                        .startedBy(orga.getId()).judge(judge.getId()).judgeAssignedAt(now)
                        .party(ArbitrationParty.of(claimant.getId(), ArbitrationPartyRole.CLAIMANT))
                        .party(ArbitrationParty.of(respondent.getId(), ArbitrationPartyRole.RESPONDENT))
                        .block(ArbitrationBlock.of(claimant.getId(), respondent.getId(), judge.getId())).build());
        // The history recorder writes the entry of a use case; the fixture stores the arbitration directly (ADR-053).
        history.append(HistoryEntry.of(HistoryOwnerType.ARBITRATION, created, null, HistoryType.PUBLIC,
                "Created arbitration", CLOCK));
        return created;
    }

    /** The web login with the id of the user profile, like the login mapper (ADR-056). */
    private static RequestPostProcessor as(final UserProfile profile) {
        List<GrantedAuthority> authorities = new ArrayList<>();
        profile.getRoles().forEach(role -> authorities.add(new SimpleGrantedAuthority("ROLE_" + role.name())));
        authorities.add(new UserProfileAuthority(profile.getId()));
        return oidcLogin().idToken(token -> token.subject(profile.getSubject()).claim("iss", ISSUER)
                .claim("preferred_username", profile.getUserName())).authorities(authorities);
    }

    private String detail() {
        return LIST + "/" + id;
    }

    /** The hidden fields of the page: what it shows of the stored arbitration. */
    private MockHttpServletRequestBuilder shown(final MockHttpServletRequestBuilder form) {
        Arbitration present = arbitrations.findById(id).orElseThrow();
        present.partyIds().forEach(party -> form.param("shownParties", party.toString()));
        return form.param("shownClaim", present.getClaim())
                .param("shownJudgment", present.getJudgment() == null ? "" : present.getJudgment())
                .param("shownJudge", present.getJudge() == null ? "" : present.getJudge().toString());
    }

    @Test
    void aPartyAndTheStartingOrgaReadTheArbitrationWithoutChangingIt() throws Exception {
        String name = arbitrations.findById(id).orElseThrow().getName();
        mvc.perform(get(LIST).with(as(claimant)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(name)))
                .andExpect(content().string(containsString("href=\"" + LIST + "\"")));
        mvc.perform(get(detail()).with(as(claimant)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("SYN Arb claimant")))
                .andExpect(content().string(containsString("SYN Arb judge")))
                .andExpect(content().string(containsString("data-dcis-arbitration-start=\"judge\"")))
                .andExpect(content().string(containsString("data-dcis-arbitration-start=\"blocklist-entry\"")))
                .andExpect(content().string(not(containsString(detail() + "/edit"))))
                .andExpect(content().string(not(containsString(detail() + "/conclude"))));
        // The orga who started the arbitration reads it and, as an orga, may challenge its judge too.
        mvc.perform(get(detail()).with(as(orga)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-dcis-arbitration-start=\"judge\"")))
                .andExpect(content().string(not(containsString(detail() + "/conclude"))));
        mvc.perform(get(LIST).queryParam("includeDeleted", "true").with(as(orga)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(name)));
        mvc.perform(get(LIST).queryParam("includeDeleted", "true").with(as(claimant)))
                .andExpect(status().isForbidden());
        mvc.perform(get(detail() + "/edit").with(as(claimant))).andExpect(status().isForbidden());
        mvc.perform(post(detail() + "/conclude").with(as(claimant)).with(csrf()).param("judgment", "Mine"))
                .andExpect(status().isForbidden());
        mvc.perform(post(detail() + "/blocklist").with(as(claimant)).with(csrf())
                        .param("first", claimant.getId().toString()).param("second", respondent.getId().toString()))
                .andExpect(status().isForbidden());
        mvc.perform(get(detail() + "/history").with(as(claimant)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Created arbitration")));
    }

    @Test
    void aStrangerAndAnAnonymousVisitorSeeNothing() throws Exception {
        String name = arbitrations.findById(id).orElseThrow().getName();
        mvc.perform(get(detail()).with(as(stranger)))
                .andExpect(Notices.notFound());
        mvc.perform(get(detail() + "/history").with(as(stranger)))
                .andExpect(status().isSeeOther());
        mvc.perform(get(LIST).with(as(stranger)))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(name))));
        mvc.perform(get(LIST + "/new").queryParam("type", "JUDGE").queryParam("id", id.toString())
                        .with(as(stranger)))
                .andExpect(Notices.notFound());
        mvc.perform(post(detail() + "/edit").with(as(stranger)).with(csrf()).param("name", "x"))
                .andExpect(status().isSeeOther());
        mvc.perform(get(detail())).andExpect(status().is3xxRedirection());
        mvc.perform(get(LIST)).andExpect(status().is3xxRedirection());
        assertThat(arbitrations.findById(id).orElseThrow().getName()).isEqualTo(name);
    }

    @Test
    void aPartyStartsAnArbitrationAboutTheJudge() throws Exception {
        mvc.perform(get(LIST + "/new").queryParam("type", "JUDGE").queryParam("id", id.toString())
                        .with(as(claimant)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"type\" value=\"JUDGE\"")));
        mvc.perform(post(LIST + "/new").with(as(claimant)).with(csrf()).param("type", "JUDGE")
                        .param("subject", id.toString()).param("name", " ").param("claim", "Bias."))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("aria-invalid=\"true\"")));

        mvc.perform(post(LIST + "/new").with(as(claimant)).with(csrf()).param("type", "JUDGE")
                        .param("subject", id.toString()).param("name", "SYN Challenge").param("claim", "Bias."))
                .andExpect(status().isSeeOther())
                .andExpect(Toasts.redirect(startsWith(LIST + "/"), "arbitration-saved"));
        List<UUID> started = jdbc.queryForList("SELECT id FROM dcis_arbitration WHERE subject_id = ?", UUID.class,
                id);
        assertThat(started).hasSize(1);
        Arbitration challenge = arbitrations.findById(started.get(0)).orElseThrow();
        assertThat(challenge.isParty(claimant.getId())).isTrue();
        assertThat(challenge.isParty(judge.getId())).isTrue();
        assertThat(challenge.getJudge()).isNotEqualTo(judge.getId());
    }

    @Test
    void theJudgeManagesTheBlocklistAndThePrecedingJudgeEditsAndConcludes() throws Exception {
        mvc.perform(get(detail()).with(as(otherJudge)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(detail() + "/blocklist/remove")))
                .andExpect(content().string(not(containsString(detail() + "/edit\""))));
        mvc.perform(post(detail() + "/blocklist/remove").with(as(otherJudge)).with(csrf())
                        .param("first", claimant.getId().toString()).param("second", respondent.getId().toString()))
                .andExpect(Toasts.redirect(detail(), "arbitration-blocklist-saved"));
        assertThat(arbitrations.findById(id).orElseThrow().getBlocklist()).isEmpty();
        // A judge who is a party never changes the blocklist.
        mvc.perform(post(detail() + "/blocklist").with(as(respondent)).with(csrf())
                        .param("first", claimant.getId().toString()).param("second", respondent.getId().toString()))
                .andExpect(status().isForbidden());
        mvc.perform(post(detail() + "/edit").with(as(otherJudge)).with(csrf()).param("name", "x"))
                .andExpect(status().isForbidden());

        mvc.perform(get(detail() + "/edit").with(as(judge)))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("name=\"version\""))));
        mvc.perform(post(detail() + "/edit").with(as(judge)).with(csrf())
                        .param("name", "SYN Renamed").param("claim", "Changed claim.")
                        .param("party", claimant.getId().toString(), respondent.getId().toString())
                        .param("partyRole", "CLAIMANT", "RESPONDENT")
                        .param("newParty", stranger.getId().toString()).param("newPartyRole", "WITNESS"))
                .andExpect(Toasts.redirect(detail(), "arbitration-saved"));
        Arbitration renamed = arbitrations.findById(id).orElseThrow();
        assertThat(renamed.getName()).isEqualTo("SYN Renamed");
        assertThat(renamed.isParty(stranger.getId())).isTrue();
        // The last save wins, but the older form does not remove the party that somebody else added meanwhile.
        mvc.perform(post(detail() + "/edit").with(as(judge)).with(csrf())
                        .param("name", "SYN Later").param("claim", "Later claim.")
                        .param("party", claimant.getId().toString(), respondent.getId().toString())
                        .param("partyRole", "CLAIMANT", "RESPONDENT"))
                .andExpect(Toasts.redirect(detail(), "arbitration-saved"));
        assertThat(arbitrations.findById(id).orElseThrow().getName()).isEqualTo("SYN Later");
        assertThat(arbitrations.findById(id).orElseThrow().isParty(stranger.getId())).isTrue();

        String page = mvc.perform(get(detail()).with(as(judge))).andReturn().getResponse().getContentAsString();
        assertThat(page).doesNotContain("name=\"version\"")
                .contains("name=\"shownClaim\" value=\"Later claim.\"", "name=\"shownParties\" value=\"" + stranger.getId());
        // A judgment about an older claim is refused.
        mvc.perform(shown(post(detail() + "/conclude")).with(as(judge)).with(csrf()).param("judgment", "SYN unseen.")
                        .with(request -> {
                            request.setParameter("shownClaim", "Changed claim.");
                            return request;
                        }))
                .andExpect(Toasts.redirect(detail(), "arbitration-conflict"));
        assertThat(arbitrations.findById(id).orElseThrow().isConcluded()).isFalse();

        mvc.perform(shown(post(detail() + "/conclude")).with(as(judge)).with(csrf()).param("judgment", " "))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("aria-invalid=\"true\"")));
        mvc.perform(shown(post(detail() + "/conclude")).with(as(judge)).with(csrf()).param("judgment", "SYN judgment."))
                .andExpect(Toasts.redirect(detail(), "arbitration-concluded"));
        assertThat(arbitrations.findById(id).orElseThrow().isConcluded()).isTrue();
        // The second submit of the same form showed an open arbitration.
        mvc.perform(shown(post(detail() + "/conclude")).with(as(judge)).with(csrf()).param("judgment", "SYN twice.")
                        .with(request -> {
                            request.setParameter("shownJudgment", "");
                            return request;
                        }))
                .andExpect(Toasts.redirect(detail(), "arbitration-conflict"));
        assertThat(arbitrations.findById(id).orElseThrow().getJudgment()).isEqualTo("SYN judgment.");
        mvc.perform(get(LIST).with(as(judge)))
                .andExpect(content().string(not(containsString("SYN Later"))));
        mvc.perform(get(LIST).queryParam("includeConcluded", "true").with(as(judge)))
                .andExpect(content().string(containsString("SYN Later")));
    }

    @Test
    void anAdminAssignsAJudgeDeletesAndRestores() throws Exception {
        mvc.perform(get(detail()).with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(detail() + "/judge")))
                .andExpect(content().string(containsString("id=\"dcis-delete-modal\"")));
        // A judge who is a party is barred; the toast names no reason.
        mvc.perform(shown(post(detail() + "/judge")).with(as(admin)).with(csrf())
                        .param("judge", respondent.getId().toString()))
                .andExpect(Toasts.redirect(detail(), "arbitration-judge-conflict"));
        mvc.perform(shown(post(detail() + "/judge")).with(as(admin)).with(csrf())
                        .param("judge", otherJudge.getId().toString()))
                .andExpect(Toasts.redirect(detail(), "arbitration-judge-assigned"));
        // The page of this admin showed another judge.
        mvc.perform(post(detail() + "/judge").with(as(admin)).with(csrf()).param("shownJudge", judge.getId().toString())
                        .param("judge", judge.getId().toString()))
                .andExpect(Toasts.redirect(detail(), "arbitration-conflict"));
        assertThat(arbitrations.findById(id).orElseThrow().getJudge()).isEqualTo(otherJudge.getId());
        mvc.perform(post(detail() + "/judge").with(as(judge)).with(csrf())
                        .param("judge", judge.getId().toString()))
                .andExpect(status().isForbidden());
        mvc.perform(post(detail() + "/delete").with(as(claimant)).with(csrf()))
                .andExpect(status().isForbidden());

        mvc.perform(post(detail() + "/delete").with(as(admin)).with(csrf()))
                .andExpect(Toasts.redirect(LIST, "arbitration-deleted"));
        assertThat(arbitrations.findById(id).orElseThrow().isDeleted()).isTrue();
        mvc.perform(get(detail()).with(as(claimant))).andExpect(status().isSeeOther());
        mvc.perform(get(detail()).with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(detail() + "/restore")));
        mvc.perform(post(detail() + "/restore").with(as(admin)).with(csrf()))
                .andExpect(Toasts.redirect(detail(), "arbitration-restored"));
        assertThat(arbitrations.findById(id).orElseThrow().isDeleted()).isFalse();
        // Deleting an arbitration that does not exist behaves as if it succeeded.
        mvc.perform(post(LIST + "/" + UUID.randomUUID() + "/delete").with(as(admin)).with(csrf()))
                .andExpect(status().isSeeOther());
    }

    @Test
    void refusedFormsNameTheirErrorsAtTheFields() throws Exception {
        String edit = mvc.perform(post(detail() + "/edit").with(as(judge)).with(csrf())
                        .param("name", "").param("claim", "")
                        .param("party", claimant.getId().toString(), respondent.getId().toString())
                        .param("partyRole", "NOBODY", "RESPONDENT"))
                .andExpect(status().isUnprocessableContent()).andReturn().getResponse().getContentAsString();
        assertThat(RefusedForms.fields(edit)).contains("arb-name", "arb-claim-input",
                "arb-party-" + claimant.getId());

        String conclude = mvc.perform(shown(post(detail() + "/conclude")).with(as(judge)).with(csrf()).param("judgment", ""))
                .andExpect(status().isUnprocessableContent()).andReturn().getResponse().getContentAsString();
        assertThat(RefusedForms.fields(conclude)).containsExactly("arb-judgment-input");
    }

    /** The comparison names the present participants like the page, although every profile is hidden (ADR-053, ADR-060). */
    @Test
    void theChangesOfAnArbitrationNameItsPresentParticipants() throws Exception {
        mvc.perform(shown(post(detail() + "/judge")).with(as(admin)).with(csrf()).param("judge", otherJudge.getId().toString())).andExpect(status().isSeeOther());
        UUID entry = jdbc.queryForObject("SELECT id FROM history_entry WHERE owner_id = ? AND revision IS NOT NULL",
                UUID.class, id);
        String changes = detail() + "/history/" + entry + "/changes";

        for (UserProfile reader : List.of(claimant, orga)) {
            String html = mvc.perform(get(changes).with(as(reader))).andExpect(status().isOk()).andReturn().getResponse()
                    .getContentAsString();
            assertThat(html).contains("SYN Arb other-judge");
        }
        assertThat(mvc.perform(get(changes).with(as(claimant))).andReturn().getResponse().getContentAsString())
                .as("the former judge stays an id for a party").contains(judge.getId().toString())
                .doesNotContain("SYN Arb judge", otherJudge.getId().toString());
        assertThat(mvc.perform(get(changes).with(as(respondent))).andReturn().getResponse().getContentAsString())
                .as("a judge sees every name").contains("SYN Arb judge", "SYN Arb other-judge");
        assertThat(mvc.perform(get(changes).with(as(stranger))).andReturn().getResponse().getContentAsString())
                .doesNotContain("SYN Arb other-judge");
    }
}
