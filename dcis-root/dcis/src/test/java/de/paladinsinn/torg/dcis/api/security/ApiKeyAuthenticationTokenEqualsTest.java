/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import de.paladinsinn.torg.dcis.application.port.in.ApiKeySignIn;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Two authentications of the same key are equal; other keys and other types are not (ADR-061).
 */
class ApiKeyAuthenticationTokenEqualsTest {
    private static final UUID PROFILE = UUID.fromString("00000000-0000-4000-8000-000000000631");

    private static ApiKeyAuthenticationToken token(final UUID key) {
        return new ApiKeyAuthenticationToken(new ApiKeySignIn(key, "dcis_0000abcd", PROFILE, "syn-user", null, null,
                Set.of(UserRole.JUDGE)));
    }

    @Test
    void theSameKeyIsEqualAndAnotherKeyOrTypeIsNot() {
        UUID key = UUID.fromString("00000000-0000-4000-8000-000000000632");
        ApiKeyAuthenticationToken token = token(key);

        assertThat(token).isEqualTo(token(key)).hasSameHashCodeAs(token(key))
                .isNotEqualTo(token(UUID.fromString("00000000-0000-4000-8000-000000000633")))
                .isNotEqualTo("token");
    }
}
