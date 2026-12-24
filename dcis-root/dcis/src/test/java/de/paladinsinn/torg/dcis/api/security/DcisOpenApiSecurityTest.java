/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.Paths;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The derivation of the security requirements of the generated OpenAPI document from the rules of the security filter
 * chain (ADR-061).
 */
class DcisOpenApiSecurityTest {
    @Test
    void publicReadsAreOptionalEverythingElseIsProtected() {
        assertThat(DcisOpenApiSecurity.allowsAnonymous(HttpMethod.GET, "/api/operative/{id}")).isTrue();
        assertThat(DcisOpenApiSecurity.allowsAnonymous(HttpMethod.GET, "/api/user-profile/{id}/history")).isTrue();
        assertThat(DcisOpenApiSecurity.allowsAnonymous(HttpMethod.GET, "/api/faction/{slug}")).isTrue();
        assertThat(DcisOpenApiSecurity.allowsAnonymous(HttpMethod.GET, "/api/user-profile/me")).isFalse();
        assertThat(DcisOpenApiSecurity.allowsAnonymous(HttpMethod.GET, "/api/user-profile/{id}/activities"))
                .isFalse();
        assertThat(DcisOpenApiSecurity.allowsAnonymous(HttpMethod.PUT, "/api/operative/{id}")).isFalse();
        assertThat(DcisOpenApiSecurity.allowsAnonymous(HttpMethod.POST, "/api/operative")).isFalse();
    }

    @Test
    void theCustomizerAddsSchemesAndRequirementsAndKeepsDeclaredOnes() {
        Operation read = new Operation();
        Operation write = new Operation();
        Operation declared = new Operation().security(List.of(new SecurityRequirement().addList("other")));
        Operation emptyDeclared = new Operation().security(List.of());
        OpenAPI openApi = new OpenAPI().paths(new Paths()
                .addPathItem("/api/operative/{id}", new PathItem().get(read).put(write))
                .addPathItem("/api/operative", new PathItem().post(declared).get(emptyDeclared)));

        new DcisOpenApiSecurity().dcisSecurityCustomizer().customise(openApi);

        assertThat(openApi.getComponents().getSecuritySchemes()).containsOnlyKeys("bearerAuth", "apiKey");
        assertThat(read.getSecurity()).containsExactly(new SecurityRequirement(),
                new SecurityRequirement().addList("bearerAuth"), new SecurityRequirement().addList("apiKey"));
        assertThat(write.getSecurity()).containsExactly(new SecurityRequirement().addList("bearerAuth"),
                new SecurityRequirement().addList("apiKey"));
        assertThat(declared.getSecurity()).containsExactly(new SecurityRequirement().addList("other"));
        assertThat(emptyDeclared.getSecurity()).hasSize(3);
    }

    @Test
    void aDocumentWithoutPathsGetsTheSchemesOnly() {
        OpenAPI openApi = new OpenAPI();

        DcisOpenApiSecurity.customize(openApi);

        assertThat(openApi.getComponents().getSecuritySchemes()).containsOnlyKeys("bearerAuth", "apiKey");
        assertThat(openApi.getPaths()).isNull();
    }
}
