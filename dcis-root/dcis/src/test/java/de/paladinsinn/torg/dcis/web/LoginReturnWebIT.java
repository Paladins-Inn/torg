/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.TestSsoRegistration;
import de.paladinsinn.torg.dcis.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.web.savedrequest.SavedRequest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.net.URI;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The page of origin of the login of the DCIS (ADR-043, ADR-064): the login link of the sidebar names the current
 * page, the start of the login saves a valid page as the saved request of the session, an explicit page replaces the
 * saved page that needed the login, and an invalid page changes nothing.
 */
@SpringBootTest
@Import({TestcontainersConfiguration.class, TestSsoRegistration.class})
class LoginReturnWebIT {
    private static final String SAVED_REQUEST = "SPRING_SECURITY_SAVED_REQUEST";
    private static final String START = "/oauth2/authorization/sso";

    @Autowired
    private WebApplicationContext context;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void theLoginLinkOfTheSidebarNamesTheCurrentPage() throws Exception {
        mvc.perform(get("/operative").queryParam("q", "syn")).andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"" + START + "?returnTo=%2Foperative%3Fq%3Dsyn\"")));
        // The notification of the login keeps the saved page that needed the login.
        mvc.perform(get("/").queryParam("notice", "login-required")).andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"" + START + "\"")))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("returnTo="))));
    }

    @Test
    void theStartOfTheLoginSavesTheExplicitPageInsteadOfTheSavedPage() throws Exception {
        MockHttpSession session = new MockHttpSession();
        mvc.perform(get("/operative/new").session(session)).andExpect(status().isSeeOther());
        assertThat(((SavedRequest) session.getAttribute(SAVED_REQUEST)).getRedirectUrl()).contains("/operative/new");

        mvc.perform(get(URI.create(START + "?returnTo=%2Fmissions%3Fpage%3D2")).session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", startsWith("https://sso.example.invalid/auth")));

        assertThat(((SavedRequest) session.getAttribute(SAVED_REQUEST)).getRedirectUrl())
                .isEqualTo("/missions?page=2");
    }

    @Test
    void anInvalidPageChangesNothing() throws Exception {
        for (String attack : List.of("%2F%2Fevil.example", "https%3A%2F%2Fevil.example", "%2F%5Cevil.example",
                "%2F%252F%252Fevil", "javascript%3Aalert(1)", "%2Fapi%2Foperatives", "%2Flogout", "%2Fcss%2Fapp.css")) {
            MockHttpSession session = new MockHttpSession();
            mvc.perform(get(URI.create(START + "?returnTo=" + attack)).session(session))
                    .andExpect(status().is3xxRedirection());
            assertThat(session.getAttribute(SAVED_REQUEST)).as(attack).isNull();
        }
    }
}
