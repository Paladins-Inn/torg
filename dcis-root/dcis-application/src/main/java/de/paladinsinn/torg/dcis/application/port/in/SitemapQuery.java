/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;

/**
 * Driving port of the sitemap of the DCIS (ADR-069). It knows no caller: it lists the pages that an anonymous visitor
 * opens, whoever asks. It never lists a user profile, a briefing, a debrief, a report, or an arbitration.
 */
@FunctionalInterface
public interface SitemapQuery {

    /**
     * @return the public pages: the lists, the factions, the operatives that may appear in a search engine, the
     *         published missions, and the rated decision points.
     */
    List<SitemapPage> publicPages();

    /**
     * A public page of the DCIS.
     *
     * @param path         the path below the context path, for example the path of a mission.
     * @param lastModified the time of the last change of its object, {@code null} for a list.
     */
    record SitemapPage(String path, OffsetDateTime lastModified) {
        /**
         * Checks the path.
         *
         * @param path         the path.
         * @param lastModified the time of the last change, may be {@code null}.
         */
        public SitemapPage {
            Objects.requireNonNull(path, "path");
        }

        /**
         * @param path the path of a list.
         * @return the page without a time of the last change.
         */
        public static SitemapPage of(final String path) {
            return new SitemapPage(path, null);
        }
    }
}
