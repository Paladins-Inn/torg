/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api;

import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCaller;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCommand;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The REST API of the shared system information in the DCIS (ADR-059): every request needs the role {@code ADMIN}; the
 * contract of the function itself is tested in {@code torg-content}. The tests check the wiring: the path, the security
 * chain of the API, and UTC timestamps.
 */
class SystemInformationApiIT extends BearerTokenApiTestSupport {
    private static final String MEDIA_TYPE = "application/vnd.1.3.6.1.4.1.33132.1.v1+json";
    private static final String BASE = "/api/system-information";
    private static final String ID = "/00000000-0000-4000-8000-000000000001";
    private static final String BODY = "{\"texts\":{\"en\":\"Maintenance\",\"de\":\"Wartung\"},"
            + "\"start\":\"2026-12-24T00:00:00Z\",\"end\":\"2026-12-24T23:59:59Z\"}";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private SystemInformationCommand command;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        command.withdraw(new SystemInformationCaller("cleanup", true));
    }

    @AfterEach
    void tearDown() {
        command.withdraw(new SystemInformationCaller("cleanup", true));
    }

    private static String token(final String group) {
        return "Bearer sysinfo_" + group;
    }

    @Test
    void anAdministratorMaintainsTheMessageWithUtcTimestamps() throws Exception {
        mvc.perform(get(BASE + "/current").header(HttpHeaders.AUTHORIZATION, token("admin")))
                .andExpect(status().isNotFound());

        mvc.perform(post(BASE).header(HttpHeaders.AUTHORIZATION, token("admin")).contentType(MEDIA_TYPE)
                        .content(BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.start").value("2026-12-24T00:00:00Z"))
                .andExpect(jsonPath("$.end").value("2026-12-24T23:59:59Z"));
        mvc.perform(get(BASE + "/current").header(HttpHeaders.AUTHORIZATION, token("admin")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.texts.en").value("Maintenance"));
        mvc.perform(get(BASE + "/history").header(HttpHeaders.AUTHORIZATION, token("admin")))
                .andExpect(status().isOk());
        mvc.perform(delete(BASE + "/current").header(HttpHeaders.AUTHORIZATION, token("admin")))
                .andExpect(status().isNoContent());
    }

    @Test
    void everybodyElseIsDeniedOnEveryPath() throws Exception {
        for (String group : new String[] {"player", "orga", "judge"}) {
            mvc.perform(get(BASE + "/current").header(HttpHeaders.AUTHORIZATION, token(group)))
                    .andExpect(status().isForbidden());
            mvc.perform(get(BASE + "/history").header(HttpHeaders.AUTHORIZATION, token(group)))
                    .andExpect(status().isForbidden());
            mvc.perform(get(BASE + ID).header(HttpHeaders.AUTHORIZATION, token(group)))
                    .andExpect(status().isForbidden());
            mvc.perform(post(BASE).header(HttpHeaders.AUTHORIZATION, token(group)).contentType(MEDIA_TYPE)
                    .content(BODY)).andExpect(status().isForbidden());
            mvc.perform(put(BASE + ID).header(HttpHeaders.AUTHORIZATION, token(group)).contentType(MEDIA_TYPE)
                    .content(BODY)).andExpect(status().isForbidden());
            mvc.perform(delete(BASE + "/current").header(HttpHeaders.AUTHORIZATION, token(group)))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(get(BASE + "/current")).andExpect(status().isUnauthorized());
        mvc.perform(post(BASE).contentType(MEDIA_TYPE).content(BODY)).andExpect(status().isUnauthorized());
        mvc.perform(get(BASE + "/history").header(HttpHeaders.AUTHORIZATION, "Bearer garbage"))
                .andExpect(status().isUnauthorized());
    }
}
