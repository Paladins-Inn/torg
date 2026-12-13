/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */


package de.paladinsinn.torg.codex.web.codex;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.AFTER_TEST_CLASS;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.BEFORE_TEST_CLASS;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The "Possibilities" value of Eternity Shards (e.g. {@code 3 [possibilities]}) shows the possibility game token icon
 * in the overview table and on the detail page, just like the token in prose.
 */
@Import(de.paladinsinn.torg.codex.TestcontainersConfiguration.class)
@SpringBootTest
@Sql(scripts = "/sql/shard-possibilities-token-seed.sql", executionPhase = BEFORE_TEST_CLASS)
@Sql(scripts = "/sql/shard-possibilities-token-cleanup.sql", executionPhase = AFTER_TEST_CLASS)
class ShardPossibilitiesTokenTest {

    private static final String TOKEN_ICON = "class=\"game-token game-token-possibilities\"";
    private static final String RAW_TOKEN = "[possibilities]";
    private static final Pattern DETAIL_LINK = Pattern.compile("href=\"(/shards/[^\"]+)\"[^>]*>\\s*Token Test Shard");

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
    void overviewTableShowsThePossibilitiesAsTokenIcon() throws Exception {
        String row = rowOf(overview());

        assertThat(row).contains(TOKEN_ICON, "(each)").doesNotContain(RAW_TOKEN);
    }

    @Test
    void detailPageShowsThePossibilitiesAttributeAsTokenIcon() throws Exception {
        Matcher link = DETAIL_LINK.matcher(overview());
        assertThat(link.find()).as("detail link of the token shard").isTrue();

        String html = mockMvc.perform(get(link.group(1)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        String attributes = html.substring(html.indexOf("Possibilities"), html.indexOf("Tapping Difficulty"));
        assertThat(attributes).contains(TOKEN_ICON, "(each)").doesNotContain(RAW_TOKEN);
    }

    private String overview() throws Exception {
        return mockMvc.perform(get("/shards"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private static String rowOf(final String html) {
        int name = html.indexOf("Token Test Shard");
        assertThat(name).as("table row of the token shard").isNotNegative();
        return html.substring(html.lastIndexOf("<tr", name), html.indexOf("</tr>", name));
    }
}
