/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

/**
 * The sitemap and the robots rules of an application (ADR-069): the service provider interface
 * {@link de.paladinsinn.torg.core.content.sitemap.SitemapEntrySource}, the cache of the relative entries, the
 * controller of {@code /sitemap.xml} and {@code /robots.txt}, the entries of the file-based articles, and the
 * auto-configuration, opt-in with {@code torg.sitemap.enabled}.
 */
package de.paladinsinn.torg.core.content.sitemap;
