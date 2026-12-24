/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import de.paladinsinn.torg.dcis.application.port.in.ApiKeyLogin;
import de.paladinsinn.torg.dcis.application.port.in.ApiKeySignIn;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * Authenticates a request to the REST API that carries an API key in the header {@value #HEADER} (ADR-061). The filter
 * runs only in the stateless security filter chain of {@code /api/**}, before the bearer token filter.
 *
 * <ul>
 *     <li>A request without the header passes unchanged: a bearer token or an anonymous call decides.</li>
 *     <li>A request with a valid key gets the authentication of the user profile of the key
 *     ({@link ApiKeyAuthenticationToken}) for this request only; the filter creates no HTTP session.</li>
 *     <li>A request with an invalid, revoked, or expired key, with the key of a deactivated profile, or with both the
 *     header and an {@code Authorization} header answers {@code 401} at once, also for a public read. The answer
 *     carries {@code WWW-Authenticate: ApiKey} and no body.</li>
 *     <li>A request with a valid key that has a rate limit and has used it up in the current minute answers
 *     {@code 429} with {@code Retry-After} (seconds) and no body ({@link ApiKeyRateLimiter}; the limit counts per
 *     pod).</li>
 * </ul>
 *
 * <p>The filter never logs the key; the use case logs the prefix or the id of the key.</p>
 */
@Slf4j
@RequiredArgsConstructor
public class ApiKeyAuthenticationFilter extends OncePerRequestFilter {
    /** The header that carries the API key. */
    public static final String HEADER = "X-API-Key";
    /** The challenge of a refused key. */
    static final String CHALLENGE = "ApiKey realm=\"dcis\"";

    @NonNull
    private final ApiKeyLogin login;
    @NonNull
    private final ApiKeyRateLimiter limiter;
    private final SecurityContextHolderStrategy contexts = SecurityContextHolder.getContextHolderStrategy();

    /**
     * Creates the filter with a rate limit on the system clock.
     *
     * @param login the authentication with API keys.
     */
    public ApiKeyAuthenticationFilter(final ApiKeyLogin login) {
        this(login, new ApiKeyRateLimiter(Clock.systemUTC()));
    }

    @Override
    protected void doFilterInternal(
            final HttpServletRequest request, final HttpServletResponse response, final FilterChain chain)
            throws ServletException, IOException {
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
        context.setAuthentication(new ApiKeyAuthenticationToken(accepted));
        contexts.setContext(context);
        chain.doFilter(request, response);
    }

    private void refuse(final HttpServletResponse response) {
        contexts.clearContext();
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, CHALLENGE);
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
    }
}
