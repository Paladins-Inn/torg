/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import de.paladinsinn.torg.core.security.application.port.in.ApiKeyLogin;
import de.paladinsinn.torg.core.security.application.service.ApiKeyRateLimiter;
import de.paladinsinn.torg.core.security.domain.RoleCatalogue;

import java.util.Objects;

/**
 * Creates the filter of the profile API keys for the security filter chain of an application (ADR-061, ADR-064), for
 * example {@code http.addFilterBefore(factory.create(), BearerTokenAuthenticationFilter.class)}. The factory is the
 * bean, not the filter: Spring Boot registers every filter bean with the servlet container, which would run it for
 * every request outside the security filter chains.
 */
public class ApiKeyAuthenticationFilterFactory {
    private final ApiKeyLogin login;
    private final ApiKeyRateLimiter limiter;
    private final RoleCatalogue catalogue;
    private final String realm;

    /**
     * @param login     the authentication with API keys.
     * @param limiter   the rate limit of the keys.
     * @param catalogue the role catalogue of the application.
     * @param realm     the realm of the challenge; see {@link ApiKeyAuthenticationFilter}.
     */
    public ApiKeyAuthenticationFilterFactory(final ApiKeyLogin login, final ApiKeyRateLimiter limiter,
                                             final RoleCatalogue catalogue, final String realm) {
        this.login = Objects.requireNonNull(login, "login");
        this.limiter = Objects.requireNonNull(limiter, "limiter");
        this.catalogue = Objects.requireNonNull(catalogue, "catalogue");
        this.realm = realm;
        // Fails fast on a malformed realm.
        create();
    }

    /**
     * @return a new filter; each security filter chain gets a filter of its own.
     */
    public ApiKeyAuthenticationFilter create() {
        return new ApiKeyAuthenticationFilter(login, limiter, catalogue, realm);
    }
}
