/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import de.paladinsinn.torg.core.security.security.ApiKeyAuthenticationFilter;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.server.PathContainer;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * The security of the REST API in the generated OpenAPI document and in Swagger UI (ADR-006, ADR-039, ADR-061).
 *
 * <p>The document declares two security schemes with fixed names: {@value #BEARER_AUTH} (HTTP bearer, a JWT of the
 * identity provider) and {@value #API_KEY} (an API key of the user profile in the header
 * {@value ApiKeyAuthenticationFilter#HEADER} of torg-security (ADR-064)). The customizer derives the requirement of every operation from the rules
 * of the security filter chain ({@link DcisSecurityConfig#PUBLIC_API_READS}), so a new controller needs no annotation:</p>
 *
 * <ul>
 *     <li>A read that the chain also allows without login lists "no credential" first:
 *     {@code security: [{}, {bearerAuth: []}, {apiKey: []}]}. Swagger UI shows the lock and the <b>Authorize</b>
 *     dialog, and an anonymous call still works.</li>
 *     <li>Every other operation needs one of the two: {@code security: [{bearerAuth: []}, {apiKey: []}]}.</li>
 *     <li>An operation that declares its own requirement (springdoc annotation {@code @SecurityRequirement}) keeps
 *     it.</li>
 * </ul>
 *
 * <p>The use cases decide the permissions in both cases; the document only shows which credential a request may
 * carry.</p>
 */
@Configuration(proxyBeanMethods = false)
public class DcisOpenApiSecurity {
    /** The name of the security scheme of the bearer tokens. */
    public static final String BEARER_AUTH = "bearerAuth";
    /** The name of the security scheme of the API keys. */
    public static final String API_KEY = "apiKey";

    /** A path variable of the OpenAPI document, for example {@code {id}}. */
    private static final Pattern VARIABLE = Pattern.compile("\\{[^/}]+}");
    /** Stands for every path variable: it matches {@code *} and the UUID patterns of the security rules. */
    private static final String SAMPLE = "00000000-0000-0000-0000-000000000000";
    /** The reads that the security filter chain allows without login. */
    private static final List<PathPattern> PUBLIC_READS = Arrays.stream(DcisSecurityConfig.PUBLIC_API_READS)
            .map(PathPatternParser.defaultInstance::parse)
            .toList();

    /**
     * @return the customizer that springdoc applies to the generated document.
     */
    @Bean
    public OpenApiCustomizer dcisSecurityCustomizer() {
        return DcisOpenApiSecurity::customize;
    }

    /**
     * Adds the security schemes and the security requirements of the operations.
     *
     * @param openApi the generated document.
     */
    static void customize(final OpenAPI openApi) {
        if (openApi.getComponents() == null) {
            openApi.setComponents(new Components());
        }
        openApi.getComponents()
                .addSecuritySchemes(BEARER_AUTH, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")
                        .description("Access token (JWT) of the identity provider. The request works with the roles "
                                + "of the token."))
                .addSecuritySchemes(API_KEY, new SecurityScheme()
                        .type(SecurityScheme.Type.APIKEY).in(SecurityScheme.In.HEADER)
                        .name(ApiKeyAuthenticationFilter.HEADER)
                        .description("API key of your user profile (tab API keys of the profile page). The request "
                                + "works with the roles stored in your user profile. Never send both credentials."));
        if (openApi.getPaths() == null) {
            return;
        }
        openApi.getPaths().forEach((path, item) -> item.readOperationsMap().forEach((method, operation) ->
                secure(operation, allowsAnonymous(HttpMethod.valueOf(method.name()), path))));
    }

    /**
     * @param method the HTTP method of an operation.
     * @param path   the path of the operation in the OpenAPI document, with variables such as {@code {id}}.
     * @return {@code true} if the security filter chain allows the operation without login.
     */
    static boolean allowsAnonymous(final HttpMethod method, final String path) {
        if (!HttpMethod.GET.equals(method)) {
            return false;
        }
        PathContainer sample = PathContainer.parsePath(VARIABLE.matcher(path).replaceAll(SAMPLE));
        return PUBLIC_READS.stream().anyMatch(pattern -> pattern.matches(sample));
    }

    private static void secure(final Operation operation, final boolean optional) {
        if (operation.getSecurity() != null && !operation.getSecurity().isEmpty()) {
            return;
        }
        List<SecurityRequirement> alternatives = new ArrayList<>();
        if (optional) {
            alternatives.add(new SecurityRequirement());
        }
        alternatives.add(new SecurityRequirement().addList(BEARER_AUTH));
        alternatives.add(new SecurityRequirement().addList(API_KEY));
        operation.setSecurity(alternatives);
    }
}
