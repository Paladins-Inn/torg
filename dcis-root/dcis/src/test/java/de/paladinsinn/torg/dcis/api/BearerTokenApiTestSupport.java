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

import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

/**
 * The shared context of the REST API contract tests (ADR-050): the default configuration plus a bearer token decoder
 * that needs no identity provider. A token has the form {@code <user>_<group>}, for example {@code alice_player} or
 * {@code orga_orga}; the group becomes the top-level group {@code /<group>} and the role exactly as with Keycloak. A
 * token {@code <user>_<group>_<realm>} also carries an issuer, for the owners of user profiles (ADR-056). All
 * subclasses share one cached context.
 */
@SpringBootTest
@Import({TestcontainersConfiguration.class, BearerTokenApiTestSupport.Tokens.class})
public abstract class BearerTokenApiTestSupport {
    /** The issuer of a token {@code <user>_<group>_<realm>} is this prefix plus the realm (ADR-056). */
    public static final String ISSUER_PREFIX = "https://sso.test.invalid/realms/";
    /**
     * The time of issue of every token, after every change of the tests: a token stands for the roles that Keycloak has
     * now, and only a token that is newer than the last change synchronizes the profile (ADR-064).
     */
    private static final Instant ISSUED_AT = Instant.now().plus(Duration.ofDays(1));

    /** Bearer tokens have the form {@code <user>_<group>}; the decoder validates them without an identity provider. */
    @TestConfiguration(proxyBeanMethods = false)
    static class Tokens {
        @Bean
        JwtDecoder jwtDecoder() {
            return token -> {
                String[] parts = token.split("_");
                if (parts.length != 2 && parts.length != 3) {
                    throw new BadJwtException("not a test token");
                }
                // Several groups are joined with "+", for example <user>_handler+commander_<realm>.
                Jwt.Builder jwt = Jwt.withTokenValue(token).header("alg", "none").subject("sub-" + parts[0])
                        .issuedAt(ISSUED_AT)
                        .claim("preferred_username", parts[0]).claim("groups",
                                Arrays.stream(parts[1].split("\\+")).map(group -> "/" + group).toList());
                // User profiles (ADR-056): a token <user>_<group>_<realm> also carries the issuer ISSUER_PREFIX +
                // <realm>, so that the caller owns the profile of (issuer, sub-<user>). Tokens of two parts carry no
                // issuer, as before.
                if (parts.length == 3) {
                    jwt.issuer(ISSUER_PREFIX + parts[2]);
                }
                return jwt.build();
            };
        }
    }
}
