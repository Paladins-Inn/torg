/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.autoconfigure;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * The client of the Keycloak Admin REST API ({@code torg.security.keycloak}, ADR-064). The client is the one SSO client
 * of the application: its client id and secret come from {@code spring.security.oauth2.client.registration.sso}, the
 * realm from {@code spring.security.oauth2.client.provider.sso.issuer-uri}; only the timeout is set here.
 */
@Getter
@Setter
@ConfigurationProperties(TorgSecurityKeycloakProperties.PREFIX)
public class TorgSecurityKeycloakProperties {
    /** The prefix of the properties. */
    public static final String PREFIX = "torg.security.keycloak";
    private static final long DEFAULT_TIMEOUT_SECONDS = 5;

    /** The timeout of the connection and of each answer. */
    private Duration timeout = Duration.ofSeconds(DEFAULT_TIMEOUT_SECONDS);
}
