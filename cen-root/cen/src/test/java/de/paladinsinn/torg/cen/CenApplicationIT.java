/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen;

import de.paladinsinn.torg.cen.application.port.in.ArticleEditorCommand;
import de.paladinsinn.torg.cen.application.port.in.ExpiryCommand;
import de.paladinsinn.torg.cen.jobs.ExpiryJob;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Starts CEN without an identity provider (ADR-065): schema validation runs against the synthetic data of
 * {@code cen-data-test}, the use cases are wired with transactions, the pages of the readers are public, and the editor
 * area is denied (fail closed).
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class CenApplicationIT {
    /** The released article of delphi-council about the synthetic decision point (cen-data-test). */
    private static final String RELEASED = "/news/40000000-0000-4000-8000-000000000001";
    /** The draft of synthetic-faction about the synthetic mission (cen-data-test). */
    private static final String DRAFT = "/news/40000000-0000-4000-8000-000000000002";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ArticleEditorCommand editor;

    @Autowired
    private ExpiryJob expiryJob;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void theUseCasesRunInTransactions() {
        assertThat(AopUtils.isAopProxy(editor)).isTrue();
        assertThat(expiryJob.run()).isInstanceOf(ExpiryCommand.ExpiryResult.class);
    }

    @Test
    void theMainPageIsPublicAndShowsTheDelphiCouncilDefault() throws Exception {
        mvc.perform(get("/")).andExpect(status().isOk())
                .andExpect(content().string(containsString("SYN Headline of the Decision Point")))
                .andExpect(content().string(containsString("<h1")))
                .andExpect(content().string(containsString("href=\"#cen-main\"")));
        mvc.perform(get("/").param("faction", "synthetic-faction")).andExpect(status().isOk())
                .andExpect(content().string(containsString("cen-faction-synthetic-faction")))
                .andExpect(content().string(containsString("SYN Headline of the Decision Point")))
                // the ticker shows the published mission, whose draft is not processed yet, by its name only
                .andExpect(content().string(containsString("aria-pressed=\"false\"")))
                .andExpect(content().string(containsString("SYN Mission")))
                .andExpect(content().string(not(containsString("SYN description of the mission."))));
        mvc.perform(get("/").param("faction", "unknown-faction")).andExpect(status().isNotFound());
        mvc.perform(get("/").header("Accept-Language", "de")).andExpect(status().isOk())
                .andExpect(content().string(containsString("lang=\"de")));
    }

    @Test
    void releasedArticlesArePublicAndDraftsAreNot() throws Exception {
        mvc.perform(get(RELEASED)).andExpect(status().isOk())
                .andExpect(content().string(containsString("SYN text of the decision point.")));
        mvc.perform(get(RELEASED).param("faction", "synthetic-faction").header("Accept-Language", "fr"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("lang=\"en\"")))
                .andExpect(content().string(containsString("torg-article-notice")));
        mvc.perform(get(DRAFT)).andExpect(status().isNotFound());
        mvc.perform(get(DRAFT).param("faction", "synthetic-faction")).andExpect(status().isNotFound());
    }

    @Test
    void healthIsPublic() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void theEditorAreaIsDeniedWithoutAnEditorRole() throws Exception {
        mvc.perform(get("/editor/drafts")).andExpect(status().isForbidden());
        mvc.perform(post("/")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "READER")
    void aSignedInUserWithoutEditorRoleIsDenied() throws Exception {
        mvc.perform(get("/editor/drafts")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(authorities = "ROLE_EDITOR_synthetic-faction")
    void aFactionEditorReachesTheEditorArea() throws Exception {
        // there is no editor page yet (C2): the request passes the security and finds no page
        mvc.perform(get("/editor/drafts")).andExpect(status().isNotFound());
    }
}
