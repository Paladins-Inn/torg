/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import de.paladinsinn.torg.core.mcp.api.McpCaller;
import de.paladinsinn.torg.core.mcp.api.McpCallerKind;
import de.paladinsinn.torg.core.mcp.autoconfigure.TorgMcpProperties;
import de.paladinsinn.torg.core.mcp.tool.McpAccessRegistry;
import de.paladinsinn.torg.core.mcp.tool.McpMetrics;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeySignIn;
import de.paladinsinn.torg.core.security.domain.RoleCatalogue;
import de.paladinsinn.torg.core.security.security.ApiKeyAuthenticationToken;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import jakarta.servlet.FilterChain;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.OAuth2ProtectedResourceMetadata;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

class McpSecurityTest {
    private static final UUID PROFILE = UUID.fromString("00000000-0000-0000-0000-000000000002");

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private static Jwt jwt() {
        Instant now = Instant.now();
        return Jwt.withTokenValue("t").header("alg", "none").subject("subject").issuedAt(now)
                .expiresAt(now.plusSeconds(60)).build();
    }

    @Test
    void theCallersOfTheCredentials() {
        McpCaller custom = new McpCaller(McpCallerKind.DRIVETHRU_KEY,
                new TestingAuthenticationToken("reader", null, "ROLE_READER"), "drivethru:reader");
        McpCallers callers = new McpCallers(List.of(auth -> Optional.empty(),
                auth -> "reader".equals(auth.getName()) ? Optional.of(custom) : Optional.empty()));

        assertThat(callers.resolve(null, "10.0.0.1"))
                .isEqualTo(new McpCaller(McpCallerKind.ANONYMOUS, null, "anonymous:10.0.0.1"));
        assertThat(callers.resolve(new AnonymousAuthenticationToken("k", "anonymous",
                AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")), "a").kind()).isEqualTo(McpCallerKind.ANONYMOUS);
        TestingAuthenticationToken unauthenticated = new TestingAuthenticationToken("x", null);
        unauthenticated.setAuthenticated(false);
        assertThat(callers.resolve(unauthenticated, "a").kind()).isEqualTo(McpCallerKind.ANONYMOUS);
        assertThat(callers.resolve(custom.authentication(), "a")).isSameAs(custom);

        ApiKeyAuthenticationToken apiKey = new ApiKeyAuthenticationToken(new ApiKeySignIn(UUID.randomUUID(), "x_",
                PROFILE, "user", null, null, Set.of(), 0), new RoleCatalogue(List.of(), Map.of()));
        assertThat(callers.resolve(apiKey, "a")).satisfies(caller -> {
            assertThat(caller.kind()).isEqualTo(McpCallerKind.API_KEY);
            assertThat(caller.rateKey()).isEqualTo("profile:" + PROFILE);
        });

        JwtAuthenticationToken withProfile = new JwtAuthenticationToken(jwt(),
                List.of(new UserProfileAuthority(PROFILE)), "subject");
        assertThat(callers.resolve(withProfile, "a").rateKey()).isEqualTo("profile:" + PROFILE);
        assertThat(callers.resolve(withProfile, "a").kind()).isEqualTo(McpCallerKind.OIDC);
        JwtAuthenticationToken withoutProfile = new JwtAuthenticationToken(jwt(), List.of(), "subject");
        assertThat(callers.resolve(withoutProfile, "a").rateKey()).isEqualTo("principal:subject");
        assertThat(callers.resolve(new TestingAuthenticationToken("other", null, "ROLE_X"), "a").kind())
                .isEqualTo(McpCallerKind.OTHER);
    }

    @Test
    void theRateLimiterCountsWindowsPerKind() {
        TorgMcpProperties.RateLimit limits = new TorgMcpProperties.RateLimit();
        limits.setAnonymousPerMinute(1);
        limits.setDrivethruPerMinute(2);
        limits.setProfilePerMinute(3);
        limits.setWritesPerMinute(1);
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-12-31T00:00:00Z"));
        Clock clock = new Clock() {
            @Override
            public ZoneOffset getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(final java.time.ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return now.get();
            }
        };
        McpRateLimiter limiter = new McpRateLimiter(limits, clock);
        McpCaller anonymous = new McpCaller(McpCallerKind.ANONYMOUS, null, "anonymous:a");
        McpCaller reader = new McpCaller(McpCallerKind.DRIVETHRU_KEY, new TestingAuthenticationToken("r", null),
                "drivethru:r");
        McpCaller api = new McpCaller(McpCallerKind.API_KEY, new TestingAuthenticationToken("p", null), "profile:p");

        assertThat(limiter.tryAcquire(anonymous)).isTrue();
        assertThat(limiter.tryAcquire(anonymous)).isFalse();
        assertThat(limiter.tryAcquire(reader)).isTrue();
        assertThat(limiter.tryAcquire(reader)).isTrue();
        assertThat(limiter.tryAcquire(reader)).isFalse();
        assertThat(limiter.tryAcquire(api)).isTrue();
        assertThat(limiter.tryAcquireWrite(api)).isTrue();
        assertThat(limiter.tryAcquireWrite(api)).isFalse();
        assertThat(limiter.retryAfterSeconds()).isEqualTo(60);

        now.set(now.get().plus(McpRateLimiter.WINDOW));
        assertThat(limiter.tryAcquire(anonymous)).isTrue();
        for (int i = 0; i < McpRateLimiter.PRUNE_AT; i++) {
            limiter.tryAcquire(new McpCaller(McpCallerKind.ANONYMOUS, null, "anonymous:" + i));
        }
        now.set(now.get().plus(McpRateLimiter.WINDOW));
        assertThat(limiter.tryAcquire(anonymous)).isTrue();
    }

    @Test
    void theOriginFilterRefusesForeignOrigins() throws Exception {
        McpOriginFilter filter = new McpOriginFilter(List.of("http://allowed.example"));
        FilterChain chain = mock(FilterChain.class);

        MockHttpServletRequest foreign = new MockHttpServletRequest("POST", "/mcp");
        foreign.addHeader("Origin", "http://evil.example");
        MockHttpServletResponse refused = new MockHttpServletResponse();
        filter.doFilter(foreign, refused, chain);
        assertThat(refused.getStatus()).isEqualTo(403);
        verifyNoInteractions(chain);

        MockHttpServletRequest without = new MockHttpServletRequest("POST", "/mcp");
        MockHttpServletResponse passed = new MockHttpServletResponse();
        filter.doFilter(without, passed, chain);
        verify(chain).doFilter(without, passed);
        assertThat(new McpOriginFilter.RequestHeaders(foreign).getHeaderNames()).contains("Origin");
    }

    @Test
    void theExclusivityFilterRefusesTwoCredentials() throws Exception {
        McpCredentialExclusivityFilter filter = new McpCredentialExclusivityFilter();
        FilterChain chain = mock(FilterChain.class);
        MockHttpServletRequest two = new MockHttpServletRequest("POST", "/mcp");
        two.addHeader("Authorization", "Bearer a");
        two.addHeader("Authorization", "Bearer b");
        MockHttpServletResponse refused = new MockHttpServletResponse();

        filter.doFilter(two, refused, chain);

        assertThat(refused.getStatus()).isEqualTo(400);
        verifyNoInteractions(chain);
    }

    @Test
    void theRateLimitFilterStoresTheCaller() throws Exception {
        McpAccessRegistry rules = new McpAccessRegistry();
        McpRateLimiter limiter = new McpRateLimiter(new TorgMcpProperties.RateLimit(), Clock.systemUTC());
        McpRateLimitFilter filter = new McpRateLimitFilter(new McpCallers(List.of()), limiter,
                new McpMetrics(new SimpleMeterRegistry(), rules));
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/mcp");
        request.setRemoteAddr("192.0.2.1");

        filter.doFilter(request, new MockHttpServletResponse(), mock(FilterChain.class));

        assertThat(request.getAttribute(McpCaller.CONTEXT_KEY))
                .isEqualTo(new McpCaller(McpCallerKind.ANONYMOUS, null, "anonymous:192.0.2.1"));
    }

    @Test
    void theSupportDerivesTheMetadata() {
        TorgMcpProperties properties = new TorgMcpProperties();
        McpSecurityChainSupport withIssuer = new McpSecurityChainSupport(properties, "/mcp", "https://idp.example",
                null, null, null);
        McpSecurityChainSupport withoutIssuer = new McpSecurityChainSupport(properties, "/mcp", null,
                null, null, null);
        properties.setAuthorizationServers(List.of("https://other.example"));
        McpSecurityChainSupport configured = new McpSecurityChainSupport(properties, "/mcp", "https://idp.example",
                null, null, null);

        assertThat(withIssuer.getAuthorizationServers()).containsExactly("https://idp.example");
        assertThat(withoutIssuer.getAuthorizationServers()).isEmpty();
        assertThat(configured.getAuthorizationServers()).containsExactly("https://other.example");

        OAuth2ProtectedResourceMetadata.Builder builder = OAuth2ProtectedResourceMetadata.builder()
                .resource("https://app.example/mcp/sso");
        withIssuer.customizeMetadata(builder);
        assertThat(builder.build().getAuthorizationServers()).hasToString("[https://idp.example]");

        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/app/mcp/sso");
        request.setContextPath("/app");
        request.setQueryString("a=b");
        assertThat(withIssuer.resourceMetadataUrl(request))
                .isEqualTo("http://localhost/app/.well-known/oauth-protected-resource/mcp/sso");
        assertThat(withIssuer.getSsoEndpoint()).isEqualTo("/mcp/sso");
    }
}
