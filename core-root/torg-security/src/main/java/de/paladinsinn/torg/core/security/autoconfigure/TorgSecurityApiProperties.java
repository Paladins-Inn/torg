/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.autoconfigure;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration of the REST API of the user profiles ({@code torg.security.api}, ADR-064). The application secures the
 * base path itself, for example with the rules of its admin API.
 */
@Getter
@Setter
@ConfigurationProperties(TorgSecurityApiProperties.PREFIX)
public class TorgSecurityApiProperties {
    /** The prefix of the properties. */
    public static final String PREFIX = "torg.security.api";

    /** Switches the REST API on; needs {@code torg.security.enabled}. */
    private boolean enabled;

    /** The base path of the REST API. */
    private String basePath = "/api/user-profile";
}
