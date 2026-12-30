/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.it;

import static org.mockito.Mockito.mock;

import de.paladinsinn.torg.core.mcp.api.McpCaller;
import de.paladinsinn.torg.core.mcp.api.McpCallerClassifier;
import de.paladinsinn.torg.core.mcp.api.McpCallerKind;
import de.paladinsinn.torg.core.mcp.api.McpCallerPolicy;
import de.paladinsinn.torg.core.mcp.api.McpExceptionClassifier;
import de.paladinsinn.torg.core.mcp.api.McpToolException;
import de.paladinsinn.torg.core.mcp.security.McpSecurityChainSupport;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeySignIn;
import de.paladinsinn.torg.core.security.application.service.ApiKeyRateLimiter;
import de.paladinsinn.torg.core.security.domain.RoleCatalogue;
import de.paladinsinn.torg.core.security.security.ApiKeyAuthenticationFilterFactory;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * The test applications of torg-mcp: the sample tools with the MCP chain of an application with every credential
 * ({@link Full}) or without any ({@link Plain}).
 */
final class TestMcpApplication {
    /** The header value prefix of the reader key of the test application, like the DriveThruRPG key of the Codex. */
    static final String READER_SCHEME = "ApiKey ";
    /** The profile API key of the test application with the role admin. */
    static final String ADMIN_KEY = "dcis_admin";

    private TestMcpApplication() {
    }

    /**
     * @param token a test token.
     * @return the ID of the user profile of the token.
     */
    static UUID profileOf(final String token) {
        return UUID.nameUUIDFromBytes(token.getBytes(StandardCharsets.UTF_8));
    }

    /** The application with API keys, bearer tokens, a reader key, and the SPIs of the application. */
    @SpringBootConfiguration
    @EnableAutoConfiguration
    static class Full {
        @Bean
        SampleTools sampleTools() {
            return new SampleTools();
        }

        @Bean
        JwtDecoder testJwtDecoder() {
            return token -> {
                if ("bad".equals(token)) {
                    throw new BadJwtException("bad token");
                }
                Instant now = Instant.now();
                return Jwt.withTokenValue(token).header("alg", "none").subject(token).issuedAt(now)
                        .expiresAt(now.plusSeconds(60)).build();
            };
        }

        @Bean
        Converter<Jwt, AbstractAuthenticationToken> testJwtConverter() {
            return jwt -> {
                String token = jwt.getSubject();
                List<GrantedAuthority> authorities = new ArrayList<>();
                if (token.startsWith("admin")) {
                    authorities.add(new SimpleGrantedAuthority("ROLE_ADMIN"));
                }
                authorities.add(new UserProfileAuthority(profileOf(token), !token.startsWith("inactive")));
                return new JwtAuthenticationToken(jwt, authorities, token);
            };
        }

        @Bean
        ApiKeyAuthenticationFilterFactory testApiKeys() {
            return new ApiKeyAuthenticationFilterFactory(presented -> ADMIN_KEY.equals(presented)
                    ? Optional.of(new ApiKeySignIn(UUID.randomUUID(), "dcis_", profileOf(presented), "key-user",
                            "https://idp.example", "key-subject", Set.of("admin"), 0))
                    : Optional.empty(),
                    mock(ApiKeyRateLimiter.class), new RoleCatalogue(List.of("admin"), Map.of()), "test");
        }

        @Bean
        SecurityFilterChain testMcpChain(final HttpSecurity http, final McpSecurityChainSupport support,
                                         final JwtDecoder decoder,
                                         final Converter<Jwt, AbstractAuthenticationToken> converter,
                                         final ApiKeyAuthenticationFilterFactory apiKeys) {
            return support.chain(http).apiKeys(apiKeys).bearer(decoder, converter)
                    .credentialFilter(new ReaderKeyFilter())
                    .afterAuthentication(new PassFilter())
                    .customize(builder -> builder.headers(headers -> headers.cacheControl(cache -> { })))
                    .build();
        }

        @Bean
        McpCallerPolicy testPolicy() {
            return policy();
        }

        @Bean
        McpCallerClassifier testReaderClassifier() {
            return authentication -> authentication instanceof TestingAuthenticationToken reader
                    ? Optional.of(new McpCaller(McpCallerKind.DRIVETHRU_KEY, reader, "drivethru:" + reader.getName()))
                    : Optional.empty();
        }

        @Bean
        McpExceptionClassifier testExceptionClassifier() {
            return failure -> failure instanceof SampleTools.SampleMissingException
                    ? Optional.of(McpToolException.notFound()) : Optional.empty();
        }
    }

    /**
     * @return the policy of the test applications: only callers with a bearer token.
     */
    static McpCallerPolicy policy() {
        return new McpCallerPolicy() {
            @Override
            public String name() {
                return "test-policy";
            }

            @Override
            public boolean permits(final McpCaller caller) {
                return caller.kind() == McpCallerKind.OIDC;
            }
        };
    }

    /** The application without any credential and without the second URL. */
    @SpringBootConfiguration
    @EnableAutoConfiguration
    static class Plain {
        @Bean
        SampleTools sampleTools() {
            return new SampleTools();
        }

        @Bean
        SecurityFilterChain testMcpChain(final HttpSecurity http, final McpSecurityChainSupport support) {
            return support.chain(http).build();
        }

        @Bean
        McpCallerPolicy testPolicy() {
            return policy();
        }
    }

    /** Authenticates the reader key of the test application, like the DriveThruRPG filter of the Codex. */
    static final class ReaderKeyFilter extends OncePerRequestFilter {
        @Override
        protected void doFilterInternal(final HttpServletRequest request, final HttpServletResponse response,
                                        final FilterChain chain) throws ServletException, IOException {
            String header = request.getHeader("Authorization");
            if (header != null && header.startsWith(READER_SCHEME)) {
                SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken(
                        header.substring(READER_SCHEME.length()), null, "ROLE_READER"));
            }
            chain.doFilter(request, response);
        }
    }

    /** A filter of the application after the authentication. */
    static final class PassFilter extends OncePerRequestFilter {
        @Override
        protected void doFilterInternal(final HttpServletRequest request, final HttpServletResponse response,
                                        final FilterChain chain) throws ServletException, IOException {
            chain.doFilter(request, response);
        }
    }
}
