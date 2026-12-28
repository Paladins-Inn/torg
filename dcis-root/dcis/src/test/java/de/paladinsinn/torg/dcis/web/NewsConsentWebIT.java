/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.dcis.OperativeRace;
import de.paladinsinn.torg.dcis.TestSsoRegistration;
import de.paladinsinn.torg.dcis.TestUserProfiles;
import de.paladinsinn.torg.dcis.TestUserProfiles.TestUser;
import de.paladinsinn.torg.dcis.TestcontainersConfiguration;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.web.context.WebApplicationContext;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The pages of the consent to the naming of an operative in Core Earth News (ADR-041): the section of the detail page,
 * the declaration, the withdrawal, and the evidences for the admins. All users and data are synthetic.
 */
@SpringBootTest
@Import({TestcontainersConfiguration.class, TestSsoRegistration.class})
class NewsConsentWebIT {
    private static final String FACTION = "delphi-council";
    private static final String EVIDENCE = "/admin/news-consent-evidence";
    @Autowired
    private WebApplicationContext context;
    @Autowired
    private OperativeCommand command;
    @Autowired
    private OperativeQuery query;
    @Autowired
    private UserProfileLogin profileLogin;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private PlatformTransactionManager transactions;
    private MockMvc mvc;
    private TestUserProfiles.Users users;
    private String run;
    private Operative operative;
    private String url;
    private String consent;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        users = new TestUserProfiles.Users(profileLogin);
        run = UUID.randomUUID().toString().substring(0, 8);
        operative = command.save(FACTION, query.newOperative(FACTION, user("alice").profileId()).toBuilder()
                .name("Op-" + run).build(), user("alice").caller("HANDLER"));
        url = "/operative/" + operative.getId();
        consent = url + "/news-consent";
    }

    @AfterEach
    void removeEvidences() {
        jdbc.update("DELETE FROM dcis_news_consent_evidence WHERE operative_id = ?", operative.getId());
    }

    private TestUser user(final String name) {
        return users.get(name + run);
    }

    private RequestPostProcessor login(final String name, final String... roles) {
        return user(name).login(roles);
    }

    private RequestPostProcessor alice() {
        return login("alice", "HANDLER");
    }

    private boolean consented() {
        return query.findById(operative.getId()).orElseThrow().hasNewsConsent();
    }

    private void grant() throws Exception {
        mvc.perform(post(consent).with(alice()).with(csrf()).param("declaration", "2026-12-28").param("language", "de")
                .param("confirmed", "true")).andExpect(Toasts.redirect(url, "news-consent-granted"));
        assertThat(consented()).isTrue();
    }

    @Test
    void theHandlerReadsConfirmsAndWithdraws() throws Exception {
        mvc.perform(get(url).with(alice())).andExpect(status().isOk())
                .andExpect(content().string(containsString("Articles may not name this operative")))
                .andExpect(content().string(containsString("href=\"" + consent + "\"")))
                .andExpect(content().string(not(containsString("dcis-news-consent-withdraw"))))
                .andExpect(content().string(not(containsString("dcis-news-consent-evidence"))));
        mvc.perform(get(consent).queryParam("lang", "de").with(alice())).andExpect(status().isOk())
                .andExpect(content().string(containsString("Ich bin mindestens 16 Jahre alt.")))
                .andExpect(content().string(containsString("name=\"declaration\" value=\"2026-12-28\"")))
                .andExpect(content().string(containsString("name=\"language\" value=\"de\"")))
                .andExpect(content().string(containsString("Version 2026-12-28")))
                .andExpect(content().string(not(containsString(" checked"))));
        grant();
        mvc.perform(get(url).with(alice()))
                .andExpect(content().string(containsString("declaration 2026-12-28.")))
                .andExpect(content().string(not(containsString("id=\"dcis-news-consent-grant\""))));
        mvc.perform(get(consent + "/withdrawal").with(alice())).andExpect(status().isOk())
                .andExpect(content().string(containsString("Articles that are already published stay.")))
                .andExpect(content().string(not(containsString("f-requested"))));
        mvc.perform(post(consent + "/withdrawal").with(alice()).with(csrf()))
                .andExpect(Toasts.redirect(url, "news-consent-withdrawn"));
        assertThat(consented()).isFalse();
        mvc.perform(get(url + "/history").with(alice()))
                .andExpect(content().string(containsString("Withdrew the consent to be named in Core Earth News")));
        mvc.perform(get(url + "/history").with(login("bob", "HANDLER")))
                .andExpect(content().string(not(containsString("Core Earth News"))));
    }

    @Test
    void theFormShowsItsErrorsAtTheCheckbox() throws Exception {
        mvc.perform(post(consent).with(alice()).with(csrf()).param("declaration", "2026-12-28").param("language", "en"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("The declaration must be confirmed.")))
                .andExpect(content().string(containsString("href=\"#f-confirmed\"")))
                .andExpect(content().string(containsString("id=\"f-confirmed-error\"")))
                .andExpect(content().string(containsString("aria-invalid=\"true\"")))
                .andExpect(content().string(not(containsString(" checked"))));
        mvc.perform(post(consent).with(alice()).with(csrf()).param("declaration", "2020-01-01").param("language", "en")
                        .param("confirmed", "true"))
                .andExpect(status().isConflict())
                .andExpect(content().string(containsString("The text of the declaration has changed.")))
                .andExpect(content().string(containsString("value=\"2026-12-28\"")))
                .andExpect(content().string(not(containsString(" checked"))));
        assertThat(consented()).isFalse();
    }

    @Test
    void aNewDeclarationIsOfferedWhileTheFormerConsentStays() throws Exception {
        grant();
        jdbc.update("UPDATE dcis_operative SET news_consent_declaration = '2020-01-01' WHERE id = ?", operative.getId());
        jdbc.update("UPDATE dcis_news_consent_evidence SET declaration = '2020-01-01' WHERE operative_id = ?",
                operative.getId());
        mvc.perform(get(url).with(alice()))
                .andExpect(content().string(containsString("declaration 2020-01-01.")))
                .andExpect(content().string(containsString("Confirm the new declaration")))
                .andExpect(content().string(containsString("dcis-news-consent-withdraw")));
        mvc.perform(get(consent).with(alice())).andExpect(content().string(containsString("There is a new version")));
        mvc.perform(post(consent).with(alice()).with(csrf()).param("declaration", "2026-12-28").param("language", "en")
                .param("confirmed", "true")).andExpect(Toasts.redirect(url, "news-consent-renewed"));
        mvc.perform(get(EVIDENCE).queryParam("operative", operative.getId().toString()).with(login("admin", "ADMIN")))
                .andExpect(content().string(containsString("Declaration 2020-01-01, Deutsch")))
                .andExpect(content().string(containsString("Declaration 2026-12-28, English")));
    }

    /** The page of the history follows the same rule as the REST API (ADR-053). */
    @Test
    void theNewHandlerReadsTheFormerConsentsButNotWhoGaveThem() throws Exception {
        grant();
        UUID bob = user("bob").profileId();
        user("bob").login("HANDLER");
        jdbc.update("UPDATE torg_user_profile SET name = 'SYN Former' WHERE id = ?", user("alice").profileId());
        jdbc.update("UPDATE dcis_operative SET owner_profile_id = ?, owner_since = now() WHERE id = ?", bob,
                operative.getId());
        mvc.perform(get(url + "/history").with(login("bob", "HANDLER"))).andExpect(status().isOk())
                .andExpect(content().string(containsString("Granted the consent to be named in Core Earth News")))
                .andExpect(content().string(not(containsString("SYN Former"))));
        mvc.perform(get(url + "/history").with(login("carol", "HANDLER")))
                .andExpect(content().string(not(containsString("Granted the consent"))));
    }

    @ParameterizedTest
    @CsvSource({"admin, 403, 303, true", "orga, 403, 403, true", "judge, 403, 403, true", "commander, 403, 403, false",
            "handler, 403, 403, false"})
    void theRolesDecide(final String role, final int granted, final int withdrawn, final boolean sees) throws Exception {
        grant();
        RequestPostProcessor other = login(role, role.toUpperCase(java.util.Locale.ROOT));
        mvc.perform(get(url).with(other)).andExpect(content().string(sees ? containsString("dcis-news-consent")
                : not(containsString("dcis-news-consent"))));
        mvc.perform(get(consent).with(other)).andExpect(status().isForbidden());
        mvc.perform(post(consent).with(other).with(csrf()).param("declaration", "2026-12-28").param("language", "en")
                .param("confirmed", "true")).andExpect(status().is(granted));
        mvc.perform(get(consent + "/withdrawal").with(other)).andExpect(status().is(withdrawn == 303 ? 200 : 403));
        if (withdrawn == 303) {
            mvc.perform(post(consent + "/withdrawal").with(other).with(csrf()))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(content().string(containsString("href=\"#f-requested\"")));
        }
        mvc.perform(post(consent + "/withdrawal").with(other).with(csrf()).param("requested", "true"))
                .andExpect(status().is(withdrawn));
        assertThat(consented()).isEqualTo(withdrawn == 403);
        mvc.perform(get(EVIDENCE).with(other)).andExpect(status().is("admin".equals(role) ? 200 : 403));
        mvc.perform(post(EVIDENCE + "/" + UUID.randomUUID() + "/hold").with(other).with(csrf()).param("held", "true"))
                .andExpect(status().is("admin".equals(role) ? 303 : 403));
    }

    @Test
    void withoutALoginWithoutATokenAndForAMissingOrDeletedOperativeNothingHappens() throws Exception {
        mvc.perform(get(url)).andExpect(content().string(not(containsString("dcis-news-consent"))));
        mvc.perform(get(consent)).andExpect(status().is3xxRedirection());
        mvc.perform(post(consent).with(csrf())).andExpect(Notices.loginRequired());
        mvc.perform(post(consent).with(alice()).param("confirmed", "true")).andExpect(status().isForbidden());
        mvc.perform(get("/operative/" + UUID.randomUUID() + "/news-consent").with(alice()))
                .andExpect(status().is3xxRedirection());
        command.pseudonymize(FACTION, operative.getId(), user("alice").caller("HANDLER"));
        mvc.perform(get(consent).with(alice())).andExpect(status().isConflict());
        mvc.perform(get(url).with(alice())).andExpect(content().string(not(containsString("dcis-news-consent-grant"))));
        assertThat(consented()).isFalse();
    }

    @Test
    void anAdminFindsTheEvidenceAndHoldsItsDeletion() throws Exception {
        grant();
        RequestPostProcessor admin = login("admin", "ADMIN");
        mvc.perform(get(url).with(admin)).andExpect(content().string(
                containsString(EVIDENCE + "?operative=" + operative.getId())));
        UUID evidence = jdbc.queryForObject("SELECT id FROM dcis_news_consent_evidence WHERE operative_id = ?",
                UUID.class, operative.getId());
        String list = EVIDENCE + "?operative=" + operative.getId() + "&profile=&page=1";
        mvc.perform(get(EVIDENCE).queryParam("operative", operative.getId().toString()).with(admin))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(user("alice").userName())))
                .andExpect(content().string(containsString("Ich bin mindestens 16 Jahre alt.")))
                .andExpect(content().string(containsString("Not before the deletion of the user profile")))
                .andExpect(content().string(containsString("Hold the deletion")));
        mvc.perform(post(EVIDENCE + "/" + evidence + "/hold").with(admin).with(csrf()).param("held", "true")
                .param("returnTo", list)).andExpect(Toasts.redirect(list, "news-consent-evidence-held"));
        jdbc.update("UPDATE dcis_news_consent_evidence SET profile_deleted_at = now(), delete_after = now(),"
                + " handler_email = NULL WHERE id = ?", evidence);
        mvc.perform(get(EVIDENCE).queryParam("profile", user("alice").profileId().toString()).with(admin))
                .andExpect(content().string(containsString("Lift the hold")))
                .andExpect(content().string(not(containsString("/user-profile?text=" + user("alice").profileId()))));
        mvc.perform(post(EVIDENCE + "/" + evidence + "/hold").with(admin).with(csrf()).param("held", "false")
                .param("returnTo", "https://evil.example/"))
                .andExpect(Toasts.redirect(EVIDENCE, "news-consent-evidence-released"));
        mvc.perform(get(EVIDENCE).queryParam("operative", "no-id").queryParam("profile", "no-id").with(admin))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("href=\"#f-operative\"")))
                .andExpect(content().string(containsString("id=\"f-profile-error\"")));
        mvc.perform(get(EVIDENCE).queryParam("operative", UUID.randomUUID().toString()).with(admin))
                .andExpect(content().string(containsString("No evidences found.")));
    }

    /** Somebody edits the operative while its handler closes the account, which ends the consent. */
    @Test
    void theClosingOfTheAccountBesideAChangeOfTheOperativeIsAConflict() throws Exception {
        grant();
        UUID profile = user("alice").profileId();
        MvcResult answer = OperativeRace.during(transactions, jdbc, operative.getId(),
                () -> mvc.perform(post("/user-profile/" + profile + "/close").with(alice()).with(csrf())).andReturn());
        assertThat(answer.getResponse().getStatus()).isEqualTo(409);
        assertThat(answer.getResponse().getContentAsString()).contains("Changed concurrently");
        assertThat(jdbc.queryForObject("SELECT closed_at IS NULL FROM torg_user_profile WHERE id = ?", Boolean.class,
                profile)).as("the account stays open").isTrue();
        assertThat(consented()).isTrue();
    }

    @Test
    void onlyAnAdminLetsTheConsentsBeSentAgain() throws Exception {
        grant();
        jdbc.update("DELETE FROM dcis_news_consent_repeat WHERE operative_id = ?", operative.getId());
        String entries = "SELECT count(*) FROM history_entry WHERE owner_id = ?";
        Integer before = jdbc.queryForObject(entries, Integer.class, operative.getId());
        for (String role : new String[] {"HANDLER", "ORGA", "JUDGE", "COMMANDER"}) {
            mvc.perform(post(EVIDENCE + "/repetition").with(login(role.toLowerCase(java.util.Locale.ROOT), role))
                    .with(csrf())).andExpect(status().isForbidden());
        }
        RequestPostProcessor admin = login("admin", "ADMIN");
        mvc.perform(post(EVIDENCE + "/repetition").with(admin)).andExpect(status().isForbidden());
        String planned = "SELECT count(*) FROM dcis_news_consent_repeat WHERE operative_id = ? AND next_at <= now()";
        assertThat(jdbc.queryForObject(planned, Integer.class, operative.getId())).isZero();
        mvc.perform(get(EVIDENCE).queryParam("lang", "de").with(admin))
                .andExpect(content().string(containsString("Alle Einwilligungen erneut senden")));
        String list = EVIDENCE + "?operative=" + operative.getId() + "&profile=&page=1";
        mvc.perform(post(EVIDENCE + "/repetition").with(admin).with(csrf()).param("returnTo", list))
                .andExpect(Toasts.redirect(list, "news-consent-repetition-planned"));
        assertThat(jdbc.queryForObject(planned, Integer.class, operative.getId())).isOne();
        assertThat(jdbc.queryForObject(entries, Integer.class, operative.getId())).as("no history").isEqualTo(before);
    }
}
