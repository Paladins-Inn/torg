/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import de.paladinsinn.torg.core.security.security.BearerTokenProfileResolver;
import de.paladinsinn.torg.core.security.security.ProfileUnavailableException;
import de.paladinsinn.torg.dcis.api.BearerTokenApiTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * A bearer token whose user profile is not available gets no role from the token alone (ADR-064): the REST API answers
 * 503, because the failure is temporary. The user is synthetic.
 */
class ProfileUnavailableApiIT extends BearerTokenApiTestSupport {
    @Autowired
    private WebApplicationContext context;
    @MockitoBean
    private BearerTokenProfileResolver profiles;

    @Test
    void anUnavailableProfileIsATemporaryFailure() throws Exception {
        when(profiles.resolve(any())).thenThrow(new ProfileUnavailableException());

        MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build()
                .perform(get("/api/system-information").header(HttpHeaders.AUTHORIZATION, "Bearer outage_admin_syn"))
                .andExpect(status().isServiceUnavailable()).andExpect(header().string(HttpHeaders.RETRY_AFTER, "60"));
    }
}
