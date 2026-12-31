/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.events;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;
import org.springframework.util.StringUtils;

import java.time.Duration;

/**
 * The settings of the published events of the catalog ({@code torg.codex.events}, ADR-003).
 *
 * @param publicBaseUrl the public address of the Torg Codex without a trailing slash, for example
 *                      {@code https://codex.example.org}; the events name the images below it. Empty for none.
 * @param ttl           how long a message of the catalog entries and of the teasers may wait in a queue before the broker
 *                      drops it; {@code 24h} if not set. The events of the factions and the cosms do not expire.
 */
@ConfigurationProperties(prefix = "torg.codex.events")
public record CatalogEventProperties(String publicBaseUrl, Duration ttl) {
    /** The time to live if none is set. */
    public static final Duration DEFAULT_TTL = Duration.ofHours(24);

    /** Normalises the address and sets the default time to live. */
    @ConstructorBinding
    public CatalogEventProperties {
        publicBaseUrl = publicBaseUrl == null ? "" : StringUtils.trimTrailingCharacter(publicBaseUrl.strip(), '/');
        if (ttl == null || ttl.isZero() || ttl.isNegative()) {
            ttl = DEFAULT_TTL;
        }
    }

    /**
     * Settings with the default time to live.
     *
     * <p>Explicit constructor: it supplies the default time to live, which a record cannot express otherwise.
     *
     * @param publicBaseUrl the public address of the Torg Codex
     */
    public CatalogEventProperties(final String publicBaseUrl) {
        this(publicBaseUrl, null);
    }
}
