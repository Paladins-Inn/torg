/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The REST API accepts only Keycloak access tokens (claim {@code typ} {@code Bearer}): the audience is the client id of
 * the DCIS, which the ID tokens of the login carry as well.
 */
class DcisAccessTokenValidatorTest {
    private final OAuth2TokenValidator<Jwt> validator = new DcisSecurityConfig().dcisAccessTokenValidator();

    private static Jwt token(final String type) {
        Jwt.Builder builder = Jwt.withTokenValue("token").header("alg", "none").subject("syn")
                .audience(List.of("dcis"));
        if (type != null) {
            builder.claim("typ", type);
        }
        return builder.build();
    }

    @Test
    void anAccessTokenPasses() {
        assertThat(validator.validate(token("Bearer")).hasErrors()).isFalse();
    }

    @Test
    void anIdTokenAndATokenWithoutTypeAreRejected() {
        assertThat(validator.validate(token("ID")).hasErrors()).isTrue();
        assertThat(validator.validate(token("Refresh")).hasErrors()).isTrue();
        assertThat(validator.validate(token(null)).hasErrors()).isTrue();
    }
}
