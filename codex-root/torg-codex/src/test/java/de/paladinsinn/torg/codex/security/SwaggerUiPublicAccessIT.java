/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.security;

import de.paladinsinn.torg.codex.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.security.GeneralSecurityException;
import java.security.KeyPairGenerator;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Swagger UI and the generated OpenAPI document are served on the application port without authentication and
 * document only the REST API ({@code /api/**}) and the Discord interactions endpoint ({@code /discord/**})
 * (ADR-006, ADR-038, ADR-039).
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "torg.codex.discord.enabled=true",
        "torg.codex.discord.application-id=app-swagger-it",
        "torg.codex.discord.bot-token=bot-token-swagger-it",
        "torg.codex.discord.register-commands=false",
        "torg.codex.discord.public-base-url=https://codex.example"})
class SwaggerUiPublicAccessIT {

    private static final String FOREIGN_ORIGIN = "https://evil.example";

    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    @DynamicPropertySource
    static void discordPublicKey(final DynamicPropertyRegistry registry) {
        registry.add("torg.codex.discord.public-key", SwaggerUiPublicAccessIT::rawPublicKeyHex);
    }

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
    void openApiDocumentIsExemptFromTheBrowserUiCorsPolicy() throws Exception {
        mockMvc.perform(get("/v3/api-docs").header(HttpHeaders.ORIGIN, FOREIGN_ORIGIN))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
        mockMvc.perform(get("/v3/api-docs/swagger-config").header(HttpHeaders.ORIGIN, FOREIGN_ORIGIN))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    private static String rawPublicKeyHex() {
        try {
            byte[] encoded = KeyPairGenerator.getInstance("Ed25519").generateKeyPair().getPublic().getEncoded();
            return HexFormat.of().formatHex(Arrays.copyOfRange(encoded, encoded.length - 32, encoded.length));
        } catch (GeneralSecurityException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
