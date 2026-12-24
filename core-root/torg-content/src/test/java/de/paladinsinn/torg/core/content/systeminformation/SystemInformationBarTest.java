/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation;

import de.paladinsinn.torg.core.content.article.ArticleRenderer;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformation;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SystemInformationBarTest {
    private static final Instant NOW = Instant.parse("2026-12-24T12:00:00Z");

    private final AtomicInteger reads = new AtomicInteger();
    private final AtomicInteger renders = new AtomicInteger();
    private final AtomicReference<Optional<SystemInformation>> current = new AtomicReference<>(Optional.empty());
    private final MutableClock clock = new MutableClock(NOW);
    private final ArticleRenderer renderer = new ArticleRenderer() {
        @Override
        public String render(final String markdown) {
            renders.incrementAndGet();
            return super.render(markdown);
        }
    };

    private SystemInformationBar bar(final Duration ttl) {
        return new SystemInformationBar(() -> {
            reads.incrementAndGet();
            return current.get();
        }, renderer, "en-GB", ttl, clock);
    }

    private static SystemInformation message(final OffsetDateTime start, final OffsetDateTime end) {
        var texts = new LinkedHashMap<String, String>();
        texts.put("en", "**Maintenance** <script>alert(1)</script>");
        texts.put("de", "Wartung");
        return SystemInformation.builder().texts(texts).start(start).end(end).build();
    }

    @Test
    void rejectsATimeToLiveOutsideOneToSixtySeconds() {
        assertThatThrownBy(() -> bar(Duration.ZERO)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> bar(Duration.ofSeconds(-1))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> bar(Duration.ofSeconds(61))).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("60 seconds");
        assertThatThrownBy(() -> bar(null)).isInstanceOf(IllegalArgumentException.class);
        assertThat(bar(Duration.ofSeconds(60))).isNotNull();
    }

    @Test
    void showsNothingWithoutAMessage() {
        assertThat(bar(Duration.ofSeconds(30)).forLocale(Locale.ENGLISH)).isEmpty();
    }

    @Test
    void rendersTheSanitisedTextOfTheLanguageOnce() {
        current.set(Optional.of(message(null, null)));
        var bar = bar(Duration.ofSeconds(30));

        var english = bar.forLocale(Locale.UK).orElseThrow();
        bar.forLocale(Locale.UK);

        assertThat(english.language()).isEqualTo("en");
        assertThat(english.html()).contains("<strong>Maintenance</strong>").doesNotContain("<script");
        assertThat(bar.forLocale(Locale.GERMAN)).map(SystemInformationBarView::html).hasValueSatisfying(
                html -> assertThat(html).contains("Wartung"));
        assertThat(bar.forLocale(Locale.FRENCH)).map(SystemInformationBarView::language).contains("en");
        assertThat(bar.forLocale(null)).map(SystemInformationBarView::language).contains("en");
        assertThat(renders).hasValue(2);
        assertThat(reads).hasValue(1);
    }

    @Test
    void readsTheMessageAgainAfterTheTimeToLive() {
        var bar = bar(Duration.ofSeconds(30));
        assertThat(bar.forLocale(Locale.ENGLISH)).isEmpty();
        current.set(Optional.of(message(null, null)));

        clock.set(NOW.plusSeconds(29));
        assertThat(bar.forLocale(Locale.ENGLISH)).isEmpty();
        clock.set(NOW.plusSeconds(30));
        assertThat(bar.forLocale(Locale.ENGLISH)).isPresent();
        assertThat(reads).hasValue(2);
    }

    @Test
    void aChangeDropsTheMemoAtOnce() {
        var bar = bar(Duration.ofSeconds(30));
        assertThat(bar.forLocale(Locale.ENGLISH)).isEmpty();
        current.set(Optional.of(message(null, null)));

        bar.changed();

        assertThat(bar.forLocale(Locale.ENGLISH)).isPresent();
    }

    @Test
    void checksTheTimeWindowOnEveryCall() {
        var start = OffsetDateTime.ofInstant(NOW.plusSeconds(10), ZoneOffset.UTC);
        current.set(Optional.of(message(start, start.plusSeconds(10))));
        var bar = bar(Duration.ofSeconds(60));

        assertThat(bar.forLocale(Locale.ENGLISH)).isEmpty();
        clock.set(NOW.plusSeconds(10));
        assertThat(bar.forLocale(Locale.ENGLISH)).isPresent();
        clock.set(NOW.plusSeconds(21));
        assertThat(bar.forLocale(Locale.ENGLISH)).isEmpty();
        assertThat(reads).hasValue(1);
    }

    @Test
    void showsNothingWithoutATextForTheLanguageAndTheDefault() {
        current.set(Optional.of(SystemInformation.builder().texts(java.util.Map.of("de", "Wartung")).build()));

        assertThat(bar(Duration.ofSeconds(30)).forLocale(Locale.FRENCH)).isEmpty();
    }

    @Test
    void aFailingReadShowsNothingForOneTimeToLive() {
        var failing = new SystemInformationBar(() -> {
            reads.incrementAndGet();
            throw new IllegalStateException("database down");
        }, renderer, "en", Duration.ofSeconds(30), clock);

        assertThat(failing.forLocale(Locale.ENGLISH)).isEmpty();
        assertThat(failing.forLocale(Locale.ENGLISH)).isEmpty();
        assertThat(reads).hasValue(1);
    }

    /** A clock the test moves. */
    private static final class MutableClock extends Clock {
        private Instant instant;

        MutableClock(final Instant instant) {
            this.instant = instant;
        }

        void set(final Instant value) {
            instant = value;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(final ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
