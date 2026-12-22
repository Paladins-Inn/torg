/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.keycloak;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * The client of the Keycloak Admin REST API ({@code dcis.keycloak-admin}, ADR-056): a confidential client with a
 * service account that may view and manage users and query groups. The values come from the mounted secret of the
 * SSO configuration (ADR-027); none of them is in the code. Without a client id, the DCIS changes no roles.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "dcis.keycloak-admin")
public class KeycloakAdminProperties {
    private static final long DEFAULT_TIMEOUT_SECONDS = 5;

    /** The issuer of the realm, for example {@code https://sso.example.org/realms/delphi-council}. */
    private String issuer;
    /** The client id of the service account; empty disables role changes. */
    private String clientId;
    /** The client secret of the service account. */
    private String clientSecret;
    /** The timeout of the connection and of each answer. */
    private Duration timeout = Duration.ofSeconds(DEFAULT_TIMEOUT_SECONDS);

    /**
     * @return {@code true} if issuer, client id, and client secret are set.
     */
    public boolean isConfigured() {
        return hasText(issuer) && hasText(clientId) && hasText(clientSecret);
    }

    private static boolean hasText(final String value) {
        return value != null && !value.isBlank();
    }
}
