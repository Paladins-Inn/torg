/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.security;

import de.paladinsinn.torg.codex.discord.DiscordEnabledTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Swagger UI and the generated OpenAPI document are served on the application port without authentication and
 * document only the REST API ({@code /api/**}) and the Discord interactions endpoint ({@code /discord/**})
 * (ADR-006, ADR-038, ADR-039). The Discord adapter is enabled through the shared {@link DiscordEnabledTestSupport}
 * context.
 */
class SwaggerUiPublicAccessIT extends DiscordEnabledTestSupport {

    private static final String FOREIGN_ORIGIN = "https://evil.example";

    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();
    }

    @Test
    void swaggerUiEntryRedirectsAnonymousUsersToTheUi() throws Exception {
        mockMvc.perform(get("/swagger-ui.html"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/swagger-ui/index.html"));
    }

    @Test
    void swaggerUiIsServedToAnonymousUsers() throws Exception {
        MvcResult result = mockMvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk())
                .andReturn();

        assertThat(result.getResponse().getContentAsString()).contains("swagger-ui");
        assertThat(result.getRequest().getSession(false)).isNull();
    }

    @Test
    void openApiDocumentListsOnlyTheRestApiAndTheDiscordEndpoint() throws Exception {
        MvcResult result = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode paths = JsonMapper.builder().build()
                .readTree(result.getResponse().getContentAsString())
                .get("paths");
        List<String> documented = paths.propertyNames().stream().toList();

        assertThat(documented)
                .contains("/discord/interactions")
                .anyMatch(path -> path.startsWith("/api/"))
                .allMatch(path -> path.startsWith("/api/") || path.startsWith("/discord/"));
        assertThat(result.getRequest().getSession(false)).isNull();
    }

    @Test
    void openApiDocumentDescribesTheDriveThruApiKeyAsOptionalForTheReaderCatalog() throws Exception {
        MvcResult result = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode document = JsonMapper.builder().build().readTree(result.getResponse().getContentAsString());
        JsonNode scheme = document.at("/components/securitySchemes/driveThruApiKey");
        assertThat(scheme.path("type").asString()).isEqualTo("apiKey");
        assertThat(scheme.path("in").asString()).isEqualTo("header");
        assertThat(scheme.path("name").asString()).isEqualTo("Authorization");

        JsonNode catalogOperation = document.at("/paths/~1api~1cosms/get");
        assertThat(catalogOperation.path("security")).hasSize(2);
        assertThat(catalogOperation.at("/security/0").size()).as("empty requirement: no key needed").isZero();
        assertThat(catalogOperation.at("/security/1").has("driveThruApiKey")).isTrue();

        JsonNode editorialOperation = document.at("/paths/~1api~1admin~1catalog~1{area}/get");
        assertThat(editorialOperation.has("security")).as("editorial API does not use the reader key").isFalse();
    }

    @Test
    void openApiDocumentIsExemptFromTheBrowserUiCorsPolicy() throws Exception {
        mockMvc.perform(get("/v3/api-docs").header(HttpHeaders.ORIGIN, FOREIGN_ORIGIN))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
        mockMvc.perform(get("/v3/api-docs/swagger-config").header(HttpHeaders.ORIGIN, FOREIGN_ORIGIN))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

}
