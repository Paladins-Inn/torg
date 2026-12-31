/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.sitemap;

import java.time.Duration;
import java.util.List;

/**
 * The rules of {@code /robots.txt} of an application (ADR-069). Each application declares one bean; without it,
 * crawlers may read everything. The file always names the sitemap.
 *
 * @param comments   the comment lines at the top of the file, without the leading {@code #}.
 * @param crawlDelay the delay between two requests of a crawler, {@code null} for none. Some crawlers, for example
 *                   Bing and Yandex, honour it; Googlebot ignores it.
 * @param disallowed the paths below the context path that crawlers must not read, for example {@code /api/}.
 */
public record RobotsRules(List<String> comments, Duration crawlDelay, List<String> disallowed) {
    /**
     * Copies the lists and checks the paths.
     *
     * @param comments   the comment lines, may be {@code null}.
     * @param crawlDelay the crawl delay, may be {@code null}.
     * @param disallowed the disallowed paths, may be {@code null}.
     */
    public RobotsRules {
        comments = comments == null ? List.of() : List.copyOf(comments);
        comments.forEach(RobotsRules::checkLine);
        if (crawlDelay != null && (crawlDelay.isNegative() || crawlDelay.isZero())) {
            throw new IllegalArgumentException("The crawl delay must be positive: " + crawlDelay);
        }
        disallowed = disallowed == null ? List.of() : List.copyOf(disallowed);
        disallowed.forEach(SitemapEntry::checkedPath);
    }

    /**
     * @return rules that let crawlers read everything.
     */
    public static RobotsRules allowAll() {
        return new RobotsRules(List.of(), null, List.of());
    }

    private static void checkLine(final String line) {
        if (line.indexOf('\n') >= 0 || line.indexOf('\r') >= 0) {
            throw new IllegalArgumentException("A comment of robots.txt must be one line: " + line);
        }
    }
}
