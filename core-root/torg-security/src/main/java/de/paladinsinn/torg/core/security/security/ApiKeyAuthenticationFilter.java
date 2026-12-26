/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import de.paladinsinn.torg.core.security.application.port.in.ApiKeyLogin;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeySignIn;
import de.paladinsinn.torg.core.security.application.service.ApiKeyRateLimiter;
import de.paladinsinn.torg.core.security.domain.RoleCatalogue;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.regex.Pattern;

/**
 * Authenticates a request that carries a profile API key in the header {@value #HEADER} (ADR-061, ADR-064). An
 * application adds the filter to its stateless security filter chain of the API, before the bearer token filter
 * ({@link ApiKeyAuthenticationFilterFactory}); the filter is no bean, so the servlet container never runs it outside a
 * security filter chain.
 *
 * <ul>
 *     <li>A request without the header passes unchanged: a bearer token, another sign-in (for example
 *     {@code Authorization: ApiKey <DriveThruRPG key>} of the readers of the Torg Codex), or an anonymous call
 *     decides.</li>
 *     <li>A request with a valid key gets the authentication of the user profile of the key
 *     ({@link ApiKeyAuthenticationToken}) for this request only; the filter creates no HTTP session.</li>
 *     <li>A request with an invalid, revoked, or expired key, with the key of an inactive profile, or with both the
 *     header and an {@code Authorization} header answers {@code 401} at once. The answer carries
 *     {@code WWW-Authenticate: ApiKey realm="<realm>"} and no body.</li>
 *     <li>A request with a valid key that has used up its rate limit in the current minute answers {@code 429} with
 *     {@code Retry-After} (seconds) and no body ({@link ApiKeyRateLimiter}; the limit counts per pod).</li>
 * </ul>
 *
 * <p>The filter never logs the key; the use case logs the prefix or the id of the key.</p>
 */
@Slf4j
public class ApiKeyAuthenticationFilter extends OncePerRequestFilter {
    /** The header that carries the API key. */
    public static final String HEADER = "X-API-Key";
    private static final Pattern REALM = Pattern.compile("[A-Za-z0-9._-]{1,64}");

    private final ApiKeyLogin login;
    private final ApiKeyRateLimiter limiter;
    private final RoleCatalogue catalogue;
    private final String challenge;
    private final SecurityContextHolderStrategy contexts = SecurityContextHolder.getContextHolderStrategy();

    /**
     * @param login     the authentication with API keys.
     * @param limiter   the rate limit of the keys.
     * @param catalogue the role catalogue of the application.
     * @param realm     the realm of the challenge, for example {@code torg-codex}: 1 to 64 letters, digits, dots,
     *                  hyphens, or underscores.
     */
    public ApiKeyAuthenticationFilter(final ApiKeyLogin login, final ApiKeyRateLimiter limiter,
                                      final RoleCatalogue catalogue, final String realm) {
        this.login = Objects.requireNonNull(login, "login");
        this.limiter = Objects.requireNonNull(limiter, "limiter");
        this.catalogue = Objects.requireNonNull(catalogue, "catalogue");
        if (realm == null || !REALM.matcher(realm).matches()) {
            throw new IllegalArgumentException("The realm of the API keys must have 1 to 64 letters, digits, dots, "
                    + "hyphens, or underscores.");
        }
        this.challenge = "ApiKey realm=\"" + realm + "\"";
    }

    @Override
    protected void doFilterInternal(final HttpServletRequest request, final HttpServletResponse response,
                                    final FilterChain chain) throws ServletException, IOException {
        String presented = request.getHeader(HEADER);
        if (presented == null) {
            chain.doFilter(request, response);
            return;
        }
        if (request.getHeader(HttpHeaders.AUTHORIZATION) != null) {
            log.info("API key refused: the request also carries an Authorization header. path={}",
                    request.getRequestURI());
            refuse(response);
            return;
        }
        Optional<ApiKeySignIn> signIn = login.authenticate(presented.strip());
        if (signIn.isEmpty()) {
            refuse(response);
            return;
        }
        ApiKeySignIn accepted = signIn.get();
        if (accepted.isRateLimited()) {
            OptionalLong wait = limiter.acquire(accepted.keyId(), accepted.rateLimit());
            if (wait.isPresent()) {
                log.info("API key refused: the rate limit is used up. key={}, limit={}, retryAfter={}",
                        accepted.keyId(), accepted.rateLimit(), wait.getAsLong());
                contexts.clearContext();
                response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(wait.getAsLong()));
                response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
                return;
            }
        }
        SecurityContext context = contexts.createEmptyContext();
        context.setAuthentication(new ApiKeyAuthenticationToken(accepted, catalogue));
        contexts.setContext(context);
        chain.doFilter(request, response);
    }

    private void refuse(final HttpServletResponse response) {
        contexts.clearContext();
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, challenge);
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
    }
}
