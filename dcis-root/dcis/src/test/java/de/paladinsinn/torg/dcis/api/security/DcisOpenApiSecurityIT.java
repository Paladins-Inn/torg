/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import com.jayway.jsonpath.JsonPath;
import de.paladinsinn.torg.dcis.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * The generated OpenAPI document declares the security schemes {@code bearerAuth} and {@code apiKey}, and every
 * operation the credentials it accepts (ADR-006, ADR-039, ADR-061): a protected operation one of the two, an operation
 * that also allows anonymous calls the empty requirement first. Swagger UI stays open without login. The context is
 * the one of {@code DcisSwaggerUiPublicAccessIT} (ADR-050).
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class DcisOpenApiSecurityIT {
    private static final List<Map<String, List<String>>> PROTECTED =
            List.of(Map.of("bearerAuth", List.of()), Map.of("apiKey", List.of()));
    private static final List<Map<String, List<String>>> OPTIONAL =
            List.of(Map.of(), Map.of("bearerAuth", List.of()), Map.of("apiKey", List.of()));

    @Autowired
    private WebApplicationContext context;

    private MockMvc mvc;
    private String document;

    @BeforeEach
    void setUp() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        document = mvc.perform(get("/v3/api-docs")).andReturn().getResponse().getContentAsString();
    }

    private Object security(final String path, final String method) {
        return JsonPath.read(document, "$.paths['" + path + "']." + method + ".security");
    }

    @Test
    void theDocumentDeclaresBothSecuritySchemes() {
        assertThat((String) JsonPath.read(document, "$.components.securitySchemes.bearerAuth.type")).isEqualTo("http");
        assertThat((String) JsonPath.read(document, "$.components.securitySchemes.bearerAuth.scheme"))
                .isEqualTo("bearer");
        assertThat((String) JsonPath.read(document, "$.components.securitySchemes.bearerAuth.bearerFormat"))
                .isEqualTo("JWT");
        assertThat((String) JsonPath.read(document, "$.components.securitySchemes.apiKey.type")).isEqualTo("apiKey");
        assertThat((String) JsonPath.read(document, "$.components.securitySchemes.apiKey.in")).isEqualTo("header");
        assertThat((String) JsonPath.read(document, "$.components.securitySchemes.apiKey.name"))
                .isEqualTo("X-API-Key");
    }

    @Test
    void protectedOperationsNeedATokenOrAKey() {
        assertThat(security("/api/operative", "post")).isEqualTo(PROTECTED);
        assertThat(security("/api/user-profile/me", "get")).isEqualTo(PROTECTED);
        assertThat(security("/api/mission", "post")).isEqualTo(PROTECTED);
        assertThat(security("/api/mission/{id}", "put")).isEqualTo(PROTECTED);
        assertThat(security("/api/mission/{id}", "delete")).isEqualTo(PROTECTED);
        assertThat(security("/api/mission/{id}/restore", "post")).isEqualTo(PROTECTED);
    }

    @Test
    void optionalOperationsAlsoAllowAnonymousCalls() {
        assertThat(security("/api/operative/{id}", "get")).isEqualTo(OPTIONAL);
        assertThat(security("/api/user-profile", "get")).isEqualTo(OPTIONAL);
        assertThat(security("/api/mission", "get")).isEqualTo(OPTIONAL);
        assertThat(security("/api/mission/{id}", "get")).isEqualTo(OPTIONAL);
    }

    @Test
    void theSystemInformationApiOfTheCoreIsDocumentedAndProtected() {
        assertThat(security("/api/system-information/current", "get")).isEqualTo(PROTECTED);
        assertThat(security("/api/system-information", "post")).isEqualTo(PROTECTED);
        assertThat(security("/api/system-information/history", "get")).isEqualTo(PROTECTED);
        assertThat(security("/api/system-information/{id}", "put")).isEqualTo(PROTECTED);
    }

    @Test
    void theSharedProfileContractAndTheSubResourcesOfTheDcisAreDocumented() {
        // The shared REST contract of torg-security serves the profiles (ADR-064) ...
        assertThat(security("/api/user-profile/{id}/roles", "put")).isEqualTo(PROTECTED);
        assertThat(security("/api/user-profile/{id}/history", "get")).isEqualTo(OPTIONAL);
        // ... and the DCIS adds its sub-resources below the same path (ADR-056).
        assertThat(security("/api/user-profile/{id}/operatives", "get")).isEqualTo(OPTIONAL);
        assertThat(security("/api/user-profile/{id}/commander-factions", "get")).isEqualTo(OPTIONAL);
        assertThat(security("/api/user-profile/{id}/commander-factions", "put")).isEqualTo(PROTECTED);
        assertThat(security("/api/user-profile/{id}/blacklist", "get")).isEqualTo(PROTECTED);
        assertThat(security("/api/user-profile/{id}/blacklist", "put")).isEqualTo(PROTECTED);
        assertThat(security("/api/user-profile/{id}/briefings", "get")).isEqualTo(PROTECTED);
    }
}
