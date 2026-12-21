/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.configuration;

import io.swagger.v3.oas.annotations.enums.SecuritySchemeIn;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.web.method.HandlerMethod;

import java.util.ArrayList;
import java.util.List;

/**
 * Declares the security scheme of the reader REST API for the generated OpenAPI document and Swagger UI
 * (ADR-006, ADR-039).
 *
 * <p>The scheme describes the {@code Authorization: ApiKey <key>} header that
 * {@link de.paladinsinn.security.ApiKeyAuthenticationFilter} reads. The key is optional: without it a request runs
 * as anonymous reader, and gated content stays censored (ADR-007). Operations reference the scheme through
 * {@link OptionalDriveThruApiKey}, so Swagger UI offers the <b>Authorize</b> button without forcing a login. The
 * customizer lists "no key" as the first alternative.
 */
@Configuration(proxyBeanMethods = false)
@SecurityScheme(
        name = OpenApiSecurityConfiguration.DRIVE_THRU_API_KEY,
        type = SecuritySchemeType.APIKEY,
        in = SecuritySchemeIn.HEADER,
        paramName = "Authorization",
        description = "Optional DriveThruRPG API key of the reader. Enter the complete header value, "
                + "`ApiKey <key>`. Without a key, the request is anonymous and gated content stays censored; "
                + "with a key, the products of the library are readable.")
public class OpenApiSecurityConfiguration {

    /** Name of the security scheme in the OpenAPI document. */
    public static final String DRIVE_THRU_API_KEY = "driveThruApiKey";

    /**
     * Adds the empty security requirement ("no key") in front of the key requirement of every operation marked with
     * {@link OptionalDriveThruApiKey}. springdoc drops an empty requirement of the annotation, and a lone key
     * requirement would show the key as mandatory.
     *
     * @return the customizer springdoc applies to every operation
     */
    @Bean
    public OperationCustomizer optionalDriveThruApiKeyCustomizer() {
        return (operation, handlerMethod) -> {
            if (isMarked(handlerMethod)) {
                List<SecurityRequirement> alternatives = new ArrayList<>();
                alternatives.add(new SecurityRequirement());
                alternatives.add(new SecurityRequirement().addList(DRIVE_THRU_API_KEY));
                operation.setSecurity(alternatives);
            }
            return operation;
        };
    }

    private static boolean isMarked(final HandlerMethod handlerMethod) {
        return AnnotatedElementUtils.hasAnnotation(handlerMethod.getMethod(), OptionalDriveThruApiKey.class)
                || AnnotatedElementUtils.hasAnnotation(handlerMethod.getBeanType(), OptionalDriveThruApiKey.class);
    }

}
