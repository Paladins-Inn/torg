/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Only access tokens pass as bearer tokens (ADR-007), as the Codex test {@code EditorialSecurityConfigTest} and the
 * DCIS test {@code DcisAccessTokenValidatorTest} check it.
 */
class AccessTokenValidatorsTest {
    private static Jwt token(final String type) {
        Jwt.Builder builder = Jwt.withTokenValue("t").header("alg", "none").subject("sub-syn");
        if (type != null) {
            builder.claim(AccessTokenValidators.TOKEN_TYPE_CLAIM, type);
        }
        return builder.build();
    }

    @Test
    void onlyAccessTokensPass() {
        OAuth2TokenValidator<Jwt> validator = AccessTokenValidators.bearerTokenType();

        assertThat(validator.validate(token("Bearer")).hasErrors()).isFalse();
        assertThat(validator.validate(token("ID")).hasErrors()).isTrue();
        assertThat(validator.validate(token(null)).hasErrors()).isTrue();
    }
}
