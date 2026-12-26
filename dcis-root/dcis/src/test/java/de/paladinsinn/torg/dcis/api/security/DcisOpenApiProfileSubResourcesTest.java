/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The security of the DCIS sub-resources of the user profiles in the OpenAPI document (ADR-056, ADR-064): the
 * operatives and the commander factions are public reads like the profile, the blacklist and every change need a
 * credential.
 */
class DcisOpenApiProfileSubResourcesTest {
    @Test
    void theOperativesAndTheCommanderFactionsArePublicReads() {
        assertThat(DcisOpenApiSecurity.allowsAnonymous(HttpMethod.GET, "/api/user-profile/{id}/operatives")).isTrue();
        assertThat(DcisOpenApiSecurity.allowsAnonymous(HttpMethod.GET, "/api/user-profile/{id}/commander-factions"))
                .isTrue();
    }

    @Test
    void theBlacklistTheActivitiesOfACommanderAndEveryChangeNeedACredential() {
        assertThat(DcisOpenApiSecurity.allowsAnonymous(HttpMethod.GET, "/api/user-profile/{id}/blacklist")).isFalse();
        assertThat(DcisOpenApiSecurity.allowsAnonymous(HttpMethod.GET, "/api/user-profile/{id}/briefings")).isFalse();
        assertThat(DcisOpenApiSecurity.allowsAnonymous(HttpMethod.GET, "/api/user-profile/{id}/reports")).isFalse();
        assertThat(DcisOpenApiSecurity.allowsAnonymous(HttpMethod.PUT, "/api/user-profile/{id}/blacklist")).isFalse();
        assertThat(DcisOpenApiSecurity.allowsAnonymous(HttpMethod.PUT, "/api/user-profile/{id}/commander-factions"))
                .isFalse();
    }
}
