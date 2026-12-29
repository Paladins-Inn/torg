/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.events;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

/**
 * The settings of the published events of the catalog ({@code torg.codex.events}, ADR-003).
 *
 * @param publicBaseUrl the public address of the Torg Codex without a trailing slash, for example
 *                      {@code https://codex.example.org}; the events name the images below it. Empty for none.
 */
@ConfigurationProperties(prefix = "torg.codex.events")
public record CatalogEventProperties(String publicBaseUrl) {
    /** Normalises the address. */
    public CatalogEventProperties {
        publicBaseUrl = publicBaseUrl == null ? "" : StringUtils.trimTrailingCharacter(publicBaseUrl.strip(), '/');
    }
}
