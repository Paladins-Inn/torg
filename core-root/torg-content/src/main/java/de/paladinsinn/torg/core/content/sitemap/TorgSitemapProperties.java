/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.sitemap;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/** Configuration of the sitemap and of {@code /robots.txt} ({@code torg.sitemap}, ADR-069). */
@Getter
@Setter
@ConfigurationProperties(TorgSitemapProperties.PREFIX)
public class TorgSitemapProperties {
    /** The prefix of the properties. */
    public static final String PREFIX = "torg.sitemap";
    /** The most pages one sitemap file may list (sitemaps.org protocol). */
    public static final int PROTOCOL_LIMIT = 50_000;

    /** Switches {@code /sitemap.xml} and {@code /robots.txt} on. */
    private boolean enabled;

    /**
     * The public address of the application with its context path, for example {@code https://dcis.example.org}.
     * Empty: the address of the request.
     */
    private String publicBaseUrl = "";

    /** How long the entries stay in the cache of a pod. */
    private Duration cacheTtl = Duration.ofHours(1);

    /** The most pages of the sitemap, at most {@value #PROTOCOL_LIMIT}. */
    private int maxEntries = PROTOCOL_LIMIT;
}
