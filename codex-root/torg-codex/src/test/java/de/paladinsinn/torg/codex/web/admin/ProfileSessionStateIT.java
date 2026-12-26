/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The per-request check of the profile state of web sessions in the Torg Codex (ADR-064, BDD
 * {@code user-profile.feature}): a profile locked during a session loses its roles on a following request, while the
 * session of an active profile keeps them. The check remembers the state for a very short time here, so the test
 * does not wait a minute.
 */
@lombok.RequiredArgsConstructor(onConstructor_ = @Autowired)
@TestPropertySource(properties = {
        "torg.security.session-state.enabled=true",
        "torg.security.session-state.max-age=PT0.2S"})
class ProfileSessionStateIT extends EditorialTestSupport {
    private static final String PROFILE_LIST = "/user-profile";

    private final WebApplicationContext context;
    private final JdbcTemplate db;
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void aProfileLockedDuringASessionLosesItsRolesOnTheNextRequest() throws Exception {
        MockHttpSession locked = browserLogin(mvc, "state-locked-admin", "state-locked-admin", List.of(ADMIN));
        MockHttpSession active = browserLogin(mvc, "state-active-admin", "state-active-admin", List.of(ADMIN));
        UUID lockedId = profileId(db, "state-locked-admin");

        mvc.perform(get(PROFILE_LIST).session(locked)).andExpect(status().isOk());
        mvc.perform(get(PROFILE_LIST).session(active)).andExpect(status().isOk());

        db.update("update torg_user_profile set locked = now() where id = ?", lockedId);

        await().atMost(Duration.ofSeconds(10)).pollInterval(Duration.ofMillis(250)).untilAsserted(() ->
                assertThat(mvc.perform(get(PROFILE_LIST).session(locked)).andReturn().getResponse().getStatus())
                        .as("the locked admin has lost the role").isIn(403, 404));
        // The same request of the other admin differs: its profile is still active.
        mvc.perform(get(PROFILE_LIST).session(active)).andExpect(status().isOk());
        // The own profile stays readable, so that its owner can restore it.
        mvc.perform(get("/user-profile/" + lockedId).session(locked)).andExpect(status().isOk());
    }
}
