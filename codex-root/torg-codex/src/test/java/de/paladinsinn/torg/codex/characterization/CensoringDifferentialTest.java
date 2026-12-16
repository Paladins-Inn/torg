/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.characterization;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Live differential test (feature {@code 001-unify-censoring-authorization}, User Story 3,
 * FR-008 / SC-001, constitution Principle V test-adequacy rule).
 *
 * <p>Issues two live MockMvc requests to the detail endpoint of the free synthetic cosm {@code SYN-cosm-Core} — one
 * anonymous, one
 * carrying {@code ROLE_sourcebook-aysle} via a generic Spring Security principal (deliberately
 * <em>not</em> a {@code DriveThruUserDetails}, to prove principal-type independence) — and asserts
 * the rendered {@code worldLaws} field genuinely differs: the owner sees the
 * {@code <IF:sourcebook-aysle>} content, the anonymous caller sees the
 * {@code <IF:!sourcebook-aysle>} upsell content.
 *
 * <p>This assertion lives directly in test code (not merely a stored snapshot), so it fails loudly
 * if the single-mechanism ownership-resolution consolidation is ever reverted.
 *
 * <p>The cosm and its world laws are synthetic base data of {@code codex-data-test} (ADR-047), so the test runs in
 * every build.
 */
@Import(de.paladinsinn.torg.codex.TestcontainersConfiguration.class)
@SpringBootTest
class CensoringDifferentialTest {

    /** The free synthetic cosm {@code SYN-cosm-Core} of {@code codex-data-test}. */
    private static final String AYSLE_COSM_DETAIL_PATH =
            "/api/cosms/5e000000-0003-4000-8000-000000000001";

    /** Text that only appears inside the {@code <IF:sourcebook-aysle>} (owner-only) block. */
    private static final String OWNER_ONLY_MARKER = "SYN-WORLD-LAWS-OWNER-ONLY";

    /** Text that only appears inside the {@code <IF:!sourcebook-aysle>} (upsell) block. */
    private static final String UPSELL_ONLY_MARKER = "SYN-WORLD-LAWS-TEASER";

    private static final RequestPostProcessor SOURCEBOOK_AYSLE_OWNER = user("fixture-owner").authorities(List.of(
            new SimpleGrantedAuthority("ROLE_core-rulebook"),
            new SimpleGrantedAuthority("ROLE_sourcebook-aysle")));

    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();
    }

    @Test
    void worldLawsDifferBetweenAnonymousAndAysleOwner() throws Exception {
        String anonymousWorldLaws = worldLaws(get(AYSLE_COSM_DETAIL_PATH));
        String ownerWorldLaws = worldLaws(get(AYSLE_COSM_DETAIL_PATH).with(SOURCEBOOK_AYSLE_OWNER));

        assertThat(ownerWorldLaws)
                .as("owner must see the <IF:sourcebook-aysle> owner-only world-law content")
                .contains(OWNER_ONLY_MARKER)
                .doesNotContain(UPSELL_ONLY_MARKER);

        assertThat(anonymousWorldLaws)
                .as("anonymous must see the <IF:!sourcebook-aysle> upsell content")
                .contains(UPSELL_ONLY_MARKER)
                .doesNotContain(OWNER_ONLY_MARKER);

        assertThat(ownerWorldLaws)
                .as("owner and anonymous worldLaws must genuinely differ (FR-008/SC-001)")
                .isNotEqualTo(anonymousWorldLaws);
    }

    private String worldLaws(MockHttpServletRequestBuilder requestBuilder) throws Exception {
        MvcResult result = mockMvc.perform(requestBuilder).andReturn();
        assertThat(result.getResponse().getStatus())
                .as("the free synthetic cosm detail must be retrievable")
                .isEqualTo(200);
        Map<String, Object> body = JsonParserFactory.getJsonParser()
                .parseMap(result.getResponse().getContentAsString());
        return String.valueOf(body.get("worldLaws"));
    }
}
