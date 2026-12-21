/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api;

import de.paladinsinn.torg.dcis.TestcontainersConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.util.List;

/**
 * The shared context of the REST API contract tests (ADR-050): the default configuration plus a bearer token decoder
 * that needs no identity provider. A token has the form {@code <user>_<group>}, for example {@code alice_player} or
 * {@code orga_orga}; the group becomes the role exactly as with Keycloak. All subclasses share one cached context.
 */
@SpringBootTest
@Import({TestcontainersConfiguration.class, BearerTokenApiTestSupport.Tokens.class})
public abstract class BearerTokenApiTestSupport {
    /** Bearer tokens have the form {@code <user>_<group>}; the decoder validates them without an identity provider. */
    @TestConfiguration(proxyBeanMethods = false)
    static class Tokens {
        @Bean
        JwtDecoder jwtDecoder() {
            return token -> {
                String[] parts = token.split("_");
                if (parts.length != 2) {
                    throw new BadJwtException("not a test token");
                }
                return Jwt.withTokenValue(token).header("alg", "none").subject("sub-" + parts[0])
                        .claim("preferred_username", parts[0]).claim("groups", List.of(parts[1])).build();
            };
        }
    }
}
