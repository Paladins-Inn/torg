/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation;

import de.paladinsinn.torg.core.application.systeminformation.SystemInformationChangeListener;
import de.paladinsinn.torg.core.content.article.ArticleRenderer;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformation;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformationPolicy;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * The bar of the system information on every page (ADR-059), with a small local memo: a pod reads the current message
 * at most once per time to live and renders each language once. The time window is checked on every call, so the bar
 * appears and disappears on time. A change on the same pod drops the memo at once ({@link #changed()}); other pods
 * follow within the time to live. The memo lives in memory only, never in Redis.
 */
@Slf4j
public class SystemInformationBar implements SystemInformationChangeListener {
    private final Supplier<Optional<SystemInformation>> current;
    private final ArticleRenderer renderer;
    private final String defaultLanguage;
    private final Duration ttl;
    private final Clock clock;
    private volatile Memo memo;

    /**
     * @param current         reads the current message, whether its time window has started or not.
     * @param renderer        renders and sanitises the Markdown.
     * @param defaultLanguage the language code whose text is shown when the language of the visitor has none.
     * @param ttl             the time to live of the memo: more than zero and at most
     *                        {@link TorgSystemInformationProperties#MAX_CACHE_TTL}.
     * @param clock           the clock of the time window and the memo.
     */
    // Explicit constructor: it checks the time to live, which Lombok cannot express.
    public SystemInformationBar(final Supplier<Optional<SystemInformation>> current, final ArticleRenderer renderer,
                                final String defaultLanguage, final Duration ttl, final Clock clock) {
        if (ttl == null || ttl.isZero() || ttl.isNegative()
                || ttl.compareTo(TorgSystemInformationProperties.MAX_CACHE_TTL) > 0) {
            throw new IllegalArgumentException("The cache TTL of the system information must be more than zero and at "
                    + "most " + TorgSystemInformationProperties.MAX_CACHE_TTL.toSeconds() + " seconds, but is " + ttl
                    + ".");
        }
        this.current = current;
        this.renderer = renderer;
        this.defaultLanguage = SystemInformationPolicy.language(defaultLanguage);
        this.ttl = ttl;
        this.clock = clock;
    }

    /**
     * @param locale the language of the visitor, may be {@code null} for the default language.
     * @return the bar to show; empty if there is no current message, its window does not contain the present, or the
     * message cannot be read.
     */
    public Optional<SystemInformationBarView> forLocale(final Locale locale) {
        var now = clock.instant();
        var entry = memo(now);
        return entry.message()
                .filter(message -> message.isShownAt(OffsetDateTime.ofInstant(now, clock.getZone())))
                .flatMap(message -> message.languageFor(locale == null ? null : locale.getLanguage(), defaultLanguage)
                        .map(language -> new SystemInformationBarView(entry.html().computeIfAbsent(language,
                                key -> renderer.render(message.getTexts().get(key))), language)));
    }

    /** Drops the memo, so the next page reads the current message again. */
    @Override
    public void changed() {
        memo = null;
    }

    private Memo memo(final Instant now) {
        var entry = memo;
        if (entry == null || !now.isBefore(entry.expires())) {
            entry = new Memo(read(), now.plus(ttl), new ConcurrentHashMap<>());
            memo = entry;
        }
        return entry;
    }

    private Optional<SystemInformation> read() {
        try {
            return current.get();
        } catch (RuntimeException e) {
            // The bar must never break a page; the memo keeps the empty result for one time to live.
            log.warn("The system information could not be read: {}", e.getMessage());
            return Optional.empty();
        }
    }

    private record Memo(Optional<SystemInformation> message, Instant expires, Map<String, String> html) {
    }
}
