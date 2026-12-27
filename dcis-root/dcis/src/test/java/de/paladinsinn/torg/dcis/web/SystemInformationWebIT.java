/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCaller;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCommand;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.dcis.TestSsoRegistration;
import de.paladinsinn.torg.dcis.TestUserProfiles;
import de.paladinsinn.torg.dcis.TestcontainersConfiguration;
import de.paladinsinn.torg.dcis.web.model.Notice;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The admin pages and the bar of the system information with the running DCIS (ADR-059): an administrator creates,
 * replaces, changes, and deletes messages and reads the history; everybody else is kept out of the pages; every visitor
 * sees the bar while the message is in its time window.
 */
@SpringBootTest
@Import({TestcontainersConfiguration.class, TestSsoRegistration.class})
class SystemInformationWebIT {
    private static final String BASE = "/admin/system-information";
    private static final String ADMIN = "it-sysinfo-admin";
    private static final String PLAYER = "it-sysinfo-player";
    private static final String BAR = "id=\"torg-system-information\"";
    private static final Pattern ID = Pattern.compile("/admin/system-information/([0-9a-f-]{36})/edit");
    private static final Pattern VERSION = Pattern.compile("name=\"version\" value=\"(\\d+)\"");

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private UserProfileLogin profileLogin;
    @Autowired
    private SystemInformationCommand command;
    @Autowired
    private JdbcTemplate jdbc;

    private MockMvc mvc;
    private TestUserProfiles.Users users;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        users = new TestUserProfiles.Users(profileLogin);
        users.withRoles(ADMIN, "ADMIN");
        users.withRoles(PLAYER, "PLAYER");
        // Old messages are never purged (ADR-059): start every test without the messages of other tests.
        jdbc.update("DELETE FROM torg_system_information_text");
        jdbc.update("DELETE FROM torg_system_information");
    }

    @AfterEach
    void tearDown() {
        withdraw();
    }

    private void withdraw() {
        command.withdraw(new SystemInformationCaller("cleanup", true));
    }

    private RequestPostProcessor admin() {
        return users.get(ADMIN).login("ADMIN");
    }

    private RequestPostProcessor player() {
        return users.get(PLAYER).login("PLAYER");
    }

    private void create(final String english, final String german, final String start, final String end)
            throws Exception {
        mvc.perform(post(BASE + "/new").with(admin()).with(csrf())
                        .param("texts[en]", english).param("texts[de]", german)
                        .param("startDate", start).param("endDate", end))
                .andExpect(status().isSeeOther())
                .andExpect(header().string("Location", Notice.SYSTEM_INFORMATION_SAVED.at(BASE)));
    }

    /** The main content of the page: the bar above it shows the current message on every page. */
    private String page(final String path) throws Exception {
        String html = mvc.perform(get(path).with(admin())).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString();
        int start = html.indexOf("<main");
        return html.substring(start, html.indexOf("</main>", start));
    }

    @Test
    void everyVisitorSeesTheBarWhileTheMessageIsInItsWindowAndNobodySeesItOtherwise() throws Exception {
        mvc.perform(get("/operative")).andExpect(status().isOk()).andExpect(content().string(not(containsString(BAR))));

        create("**Maintenance** tonight", "Wartung heute Nacht", "", "");

        mvc.perform(get("/operative"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(BAR)))
                .andExpect(content().string(containsString("<strong>Maintenance</strong> tonight")))
                .andExpect(content().string(containsString("aria-label=\"System information\"")));
        mvc.perform(get("/operative").param("lang", "de"))
                .andExpect(content().string(containsString("Wartung heute Nacht")));
        mvc.perform(get("/operative").with(player())).andExpect(content().string(containsString(BAR)));

        // a message that starts tomorrow or ended yesterday is not shown
        create("Later", "Später", LocalDate.now().plusDays(2).toString(), "");
        mvc.perform(get("/operative")).andExpect(content().string(not(containsString(BAR))));
        create("Past", "Vorbei", LocalDate.now().minusDays(5).toString(), LocalDate.now().minusDays(2).toString());
        mvc.perform(get("/operative")).andExpect(content().string(not(containsString(BAR))));
    }

    @Test
    void anAdministratorCreatesReplacesAndDeletesTheCurrentMessage() throws Exception {
        assertThat(page(BASE)).contains("There is no current system information.");

        create("First message", "Erste Nachricht", "", "");
        String current = page(BASE);
        assertThat(current).contains("First message").contains("system-information-delete-modal");
        mvc.perform(get(BASE).with(admin()).queryParam("notice", Notice.SYSTEM_INFORMATION_SAVED.code()))
                .andExpect(content().string(containsString("The system information is saved.")))
                .andExpect(content().string(containsString("data-torg-toast-code=\"system-information-saved\"")));

        // a new message replaces the current one, which becomes an old message
        create("Second message", "Zweite Nachricht", "", "");
        assertThat(page(BASE)).contains("Second message").doesNotContain("First message");
        assertThat(page(BASE + "/history")).contains("First message").doesNotContain("Second message");

        mvc.perform(post(BASE + "/delete").with(admin()).with(csrf()))
                .andExpect(status().isSeeOther())
                .andExpect(header().string("Location", Notice.SYSTEM_INFORMATION_DELETED.at(BASE)));
        assertThat(page(BASE)).contains("There is no current system information.");
        assertThat(page(BASE + "/history")).contains("Second message").contains("First message");
        mvc.perform(get("/operative")).andExpect(content().string(not(containsString(BAR))));

        // nothing to delete any more
        mvc.perform(post(BASE + "/delete").with(admin()).with(csrf()))
                .andExpect(status().isSeeOther())
                .andExpect(header().string("Location", Notice.NOT_FOUND.path()));
    }

    @Test
    void anAdministratorChangesAnOldMessageFromTheHistory() throws Exception {
        create("Old message", "Alte Nachricht", "", "");
        create("New message", "Neue Nachricht", "", "");
        String history = page(BASE + "/history");
        Matcher edit = ID.matcher(history);
        assertThat(edit.find()).isTrue();
        String id = edit.group(1);

        String detail = page(BASE + "/" + id);
        assertThat(detail).contains("Old message").contains("Old").doesNotContain("system-information-delete-modal");
        String form = page(BASE + "/" + id + "/edit");
        Matcher version = VERSION.matcher(form);
        assertThat(version.find()).isTrue();

        mvc.perform(post(BASE + "/" + id + "/edit").with(admin()).with(csrf())
                        .param("version", version.group(1)).param("texts[en]", "Corrected old message")
                        .param("texts[de]", "Alte Nachricht"))
                .andExpect(status().isSeeOther())
                .andExpect(header().string("Location", Notice.SYSTEM_INFORMATION_SAVED.at(BASE + "/" + id)));
        assertThat(page(BASE + "/" + id)).contains("Corrected old message");
        // it stays an old message, and the current message stays current
        assertThat(page(BASE)).contains("New message");
        assertThat(page(BASE + "/history")).contains("Corrected old message");

        // a change with an outdated version shows the conflict as a toast
        mvc.perform(post(BASE + "/" + id + "/edit").with(admin()).with(csrf())
                        .param("version", version.group(1)).param("texts[en]", "Stale change"))
                .andExpect(status().isSeeOther())
                .andExpect(header().string("Location", Notice.SYSTEM_INFORMATION_CONFLICT.at(BASE + "/" + id)));
        assertThat(page(BASE + "/" + id)).doesNotContain("Stale change");
    }

    @Test
    void aRejectedFormShowsTheErrorsAtTheFields() throws Exception {
        mvc.perform(post(BASE + "/new").with(admin()).with(csrf()).param("texts[en]", " ").param("texts[de]", "x"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("This value is required.")));

        create("Valid", "Gültig", "", "");
        UUID id = UUID.fromString(ID.matcher(page(BASE)).results().findFirst().orElseThrow().group(1));
        mvc.perform(post(BASE + "/" + id + "/edit").with(admin()).with(csrf()).param("version", "0")
                        .param("texts[en]", "").param("texts[de]", "x"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("This value is required.")));
    }

    @Test
    void theHistoryPagesLikeTheOtherLists() throws Exception {
        for (int i = 0; i < SystemInformationPagesController.PAGE_SIZE + 2; i++) {
            create("Message " + i, "Nachricht " + i, "", "");
        }
        assertThat(page(BASE + "/history")).contains("torg-pager").contains("page=2");
        assertThat(page(BASE + "/history?page=2")).contains("Message ");
        // a page before the first reads the first page
        mvc.perform(get(BASE + "/history").param("page", "0").with(admin())).andExpect(status().isOk());
    }

    @Test
    void anUnknownMessageLeadsBackWithTheNotificationNotFound() throws Exception {
        mvc.perform(get(BASE + "/" + UUID.randomUUID()).with(admin()))
                .andExpect(status().isSeeOther())
                .andExpect(header().string("Location", Notice.NOT_FOUND.path()));
        mvc.perform(get(BASE + "/" + UUID.randomUUID() + "/edit").with(admin()))
                .andExpect(status().isSeeOther());
    }

    @Test
    void everybodyElseIsKeptOutOfTheAdminPages() throws Exception {
        for (String path : new String[] {BASE, BASE + "/history", BASE + "/new", BASE + "/" + UUID.randomUUID(),
                BASE + "/" + UUID.randomUUID() + "/edit"}) {
            // A signed-in user who is no admin goes back with the toast (F38), here to the home page without a referer.
            mvc.perform(get(path).with(player())).andExpect(status().isSeeOther())
                    .andExpect(header().string("Location", Notice.ACCESS_DENIED_ADMIN.path()));
            mvc.perform(get(path)).andExpect(status().isSeeOther())
                    .andExpect(header().string("Location", Notice.LOGIN_REQUIRED.path()));
        }
        mvc.perform(post(BASE + "/new").with(player()).with(csrf()).param("texts[en]", "Nope"))
                .andExpect(status().isSeeOther())
                .andExpect(header().string("Location", Notice.ACCESS_DENIED_ADMIN.path()));
        mvc.perform(post(BASE + "/delete").with(player()).with(csrf())).andExpect(status().isSeeOther())
                .andExpect(header().string("Location", Notice.ACCESS_DENIED_ADMIN.path()));
        mvc.perform(post(BASE + "/new").with(admin()).param("texts[en]", "No token"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/operative")).andExpect(content().string(not(containsString(BAR))));
    }

    @Test
    void onlyAnAdministratorSeesTheAdminMenu() throws Exception {
        String menu = "href=\"/admin/system-information\"";
        mvc.perform(get("/operative").with(admin())).andExpect(content().string(containsString(menu)))
                .andExpect(content().string(containsString("dcis-admin-menu")));
        mvc.perform(get("/operative").with(player())).andExpect(content().string(not(containsString(menu))));
        mvc.perform(get("/operative")).andExpect(content().string(not(containsString(menu))));
    }
}
