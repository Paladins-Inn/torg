/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.sitemap;

import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Collects the pages of all {@link SitemapEntrySource sources} and keeps them for a while (ADR-069). The cache holds
 * only relative paths, so a forged {@code Host} header of one request can never reach the sitemap of another visitor.
 * A path that two sources list stays once, with the data of the first source. The sitemap lists at most the
 * configured number of pages; the rest is left out with a warning.
 */
@Slf4j
public class SitemapCatalog {
    private final List<SitemapEntrySource> sources;
    private final Duration ttl;
    private final int maxEntries;
    private final Clock clock;
    private final AtomicReference<Snapshot> cache = new AtomicReference<>();

    /**
     * @param sources    the sources of the pages, in their order.
     * @param ttl        how long the pages stay in the cache; more than zero.
     * @param maxEntries the most pages, between one and {@value TorgSitemapProperties#PROTOCOL_LIMIT}.
     * @param clock      the clock of the cache.
     */
    public SitemapCatalog(final List<SitemapEntrySource> sources, final Duration ttl, final int maxEntries,
                          final Clock clock) {
        this.sources = List.copyOf(sources);
        this.ttl = Objects.requireNonNull(ttl, "ttl");
        if (ttl.isNegative() || ttl.isZero()) {
            throw new IllegalArgumentException("The time to live of the sitemap must be positive: " + ttl);
        }
        if (maxEntries < 1 || maxEntries > TorgSitemapProperties.PROTOCOL_LIMIT) {
            throw new IllegalArgumentException("The sitemap lists between 1 and "
                    + TorgSitemapProperties.PROTOCOL_LIMIT + " pages: " + maxEntries);
        }
        this.maxEntries = maxEntries;
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * @return the pages of the sitemap, from the cache while it is fresh.
     */
    public List<SitemapEntry> entries() {
        Instant now = clock.instant();
        Snapshot current = cache.get();
        if (current != null && now.isBefore(current.expires())) {
            return current.entries();
        }
        List<SitemapEntry> collected = collect();
        cache.set(new Snapshot(collected, now.plus(ttl)));
        return collected;
    }

    private List<SitemapEntry> collect() {
        Map<String, SitemapEntry> byPath = new LinkedHashMap<>();
        for (SitemapEntrySource source : sources) {
            for (SitemapEntry entry : source.entries()) {
                byPath.putIfAbsent(entry.path(), entry);
            }
        }
        List<SitemapEntry> result = new ArrayList<>(byPath.values());
        if (result.size() > maxEntries) {
            log.atWarn().addKeyValue("pages", result.size()).addKeyValue("limit", maxEntries)
                    .log("The sitemap has more pages than its limit; the rest is left out.");
            result = result.subList(0, maxEntries);
        }
        log.debug("Collected the sitemap. pages={}", result.size());
        return List.copyOf(result);
    }

    private record Snapshot(List<SitemapEntry> entries, Instant expires) {
    }
}
