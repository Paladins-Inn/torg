/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.dcis.TestSsoRegistration;
import de.paladinsinn.torg.dcis.TestUserProfiles;
import de.paladinsinn.torg.dcis.TestcontainersConfiguration;
import de.paladinsinn.torg.dcis.web.model.Notice;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * A signed-in user who is no administrator and opens an admin page of the system information is led back to the last
 * page with the notification {@code access-denied-admin}; an anonymous visitor has to log in (ADR-059).
 */
@SpringBootTest
@Import({TestcontainersConfiguration.class, TestSsoRegistration.class})
class SystemInformationAdminAccessWebIT {
    private static final String BASE = "/admin/system-information";
    private static final String[] ROLES = {"HANDLER", "JUDGE", "ORGA"};

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private UserProfileLogin profileLogin;

    private MockMvc mvc;
    private TestUserProfiles.Users users;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        users = new TestUserProfiles.Users(profileLogin);
        for (String role : ROLES) {
            users.withRoles("it-admin-access-" + role.toLowerCase(), role);
        }
    }

    @Test
    void handlerJudgeAndOrgaAreLedBackToTheLastPageWithTheNotice() throws Exception {
        for (String role : ROLES) {
            var user = users.get("it-admin-access-" + role.toLowerCase());
            mvc.perform(get(BASE).with(user.login(role)).header(HttpHeaders.REFERER, "http://localhost/operative"))
                    .andExpect(status().isSeeOther())
                    .andExpect(header().string("Location", Notice.ACCESS_DENIED_ADMIN.at("/operative")));
            mvc.perform(get(BASE + "/history").with(user.login(role)))
                    .andExpect(status().isSeeOther())
                    .andExpect(header().string("Location", Notice.ACCESS_DENIED_ADMIN.path()));
        }
    }

    @Test
    void anAnonymousVisitorStillHasToLogIn() throws Exception {
        mvc.perform(get(BASE)).andExpect(status().isSeeOther())
                .andExpect(header().string("Location", Notice.LOGIN_REQUIRED.path()));
    }
}
