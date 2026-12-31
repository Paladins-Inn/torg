/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.sitemap;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The cache of the sitemap collects the sources once per period and keeps each path once (ADR-069). */
class SitemapCatalogTest {
    private static final Instant START = Instant.parse("2026-12-31T10:00:00Z");

    @Test
    void aPathOfTwoSourcesStaysOnceWithTheDataOfTheFirstSource() {
        Instant first = Instant.parse("2026-12-01T00:00:00Z");
        SitemapEntrySource one = () -> List.of(SitemapEntry.of("/", first), SitemapEntry.of("/a"));
        SitemapEntrySource two = () -> List.of(SitemapEntry.of("/"), SitemapEntry.of("/b"));

        List<SitemapEntry> entries = new SitemapCatalog(List.of(one, two), Duration.ofHours(1), 100,
                Clock.fixed(START, ZoneOffset.UTC)).entries();

        assertThat(entries).extracting(SitemapEntry::path).containsExactly("/", "/a", "/b");
        assertThat(entries.getFirst().lastModified()).isEqualTo(first);
    }

    @Test
    void theSourcesAreReadAgainOnlyAfterTheTimeToLive() {
        AtomicInteger reads = new AtomicInteger();
        SitemapEntrySource counting = () -> List.of(SitemapEntry.of("/" + reads.incrementAndGet()));
        MutableClock clock = new MutableClock(START);
        SitemapCatalog catalog = new SitemapCatalog(List.of(counting), Duration.ofHours(1), 100, clock);

        assertThat(catalog.entries()).extracting(SitemapEntry::path).containsExactly("/1");
        clock.now = START.plus(Duration.ofMinutes(59));
        assertThat(catalog.entries()).extracting(SitemapEntry::path).containsExactly("/1");
        clock.now = START.plus(Duration.ofHours(1));
        assertThat(catalog.entries()).extracting(SitemapEntry::path).containsExactly("/2");
        assertThat(reads).hasValue(2);
    }

    @Test
    void theSitemapListsAtMostTheLimit() {
        SitemapEntrySource many = () -> IntStream.range(0, 5).mapToObj(i -> SitemapEntry.of("/" + i)).toList();

        List<SitemapEntry> entries = new SitemapCatalog(List.of(many), Duration.ofHours(1), 3,
                Clock.fixed(START, ZoneOffset.UTC)).entries();

        assertThat(entries).extracting(SitemapEntry::path).containsExactly("/0", "/1", "/2");
    }

    @Test
    void theSettingsAreChecked() {
        Clock clock = Clock.fixed(START, ZoneOffset.UTC);
        List<SitemapEntrySource> none = List.of();

        assertThatThrownBy(() -> new SitemapCatalog(none, Duration.ZERO, 1, clock))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SitemapCatalog(none, Duration.ofSeconds(-1), 1, clock))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SitemapCatalog(none, Duration.ofHours(1), 0, clock))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SitemapCatalog(none, Duration.ofHours(1), 50_001, clock))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SitemapCatalog(none, null, 1, clock)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new SitemapCatalog(none, Duration.ofHours(1), 1, null))
                .isInstanceOf(NullPointerException.class);
        assertThat(new SitemapCatalog(none, Duration.ofHours(1), 50_000, clock).entries()).isEmpty();
    }

    private static final class MutableClock extends Clock {
        private Instant now;

        private MutableClock(final Instant now) {
            this.now = now;
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(final java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
