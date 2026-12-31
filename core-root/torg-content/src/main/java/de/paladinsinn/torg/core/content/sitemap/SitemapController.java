/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.sitemap;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Objects;

/**
 * Serves {@code /sitemap.xml} and {@code /robots.txt} (ADR-069). Both answers are the same for every visitor: the
 * controller reads no caller. The absolute addresses use the configured public base URL, or else the address of the
 * request; the cache of {@link SitemapCatalog} holds only relative paths.
 */
@RestController
public class SitemapController {
    /** The path of the sitemap. */
    public static final String SITEMAP_PATH = "/sitemap.xml";
    /** The path of the robots rules. */
    public static final String ROBOTS_PATH = "/robots.txt";

    private static final MediaType XML = new MediaType(MediaType.APPLICATION_XML, StandardCharsets.UTF_8);
    private static final MediaType TEXT = new MediaType(MediaType.TEXT_PLAIN, StandardCharsets.UTF_8);

    private final SitemapCatalog catalog;
    private final RobotsRules rules;
    private final String publicBaseUrl;

    /**
     * @param catalog       the cached pages.
     * @param rules         the robots rules of the application.
     * @param publicBaseUrl the public address with the context path; blank for the address of the request.
     */
    public SitemapController(final SitemapCatalog catalog, final RobotsRules rules, final String publicBaseUrl) {
        this.catalog = Objects.requireNonNull(catalog, "catalog");
        this.rules = Objects.requireNonNull(rules, "rules");
        this.publicBaseUrl = checkedBaseUrl(publicBaseUrl);
    }

    /**
     * @param request the request; its address is used only without a configured public base URL.
     * @return the sitemap after the sitemaps.org protocol 0.9, with the language versions as {@code xhtml:link}.
     */
    @GetMapping(SITEMAP_PATH)
    public ResponseEntity<String> sitemap(final HttpServletRequest request) {
        String base = baseUrl(request);
        StringBuilder xml = new StringBuilder()
                .append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
                .append("<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\"")
                .append(" xmlns:xhtml=\"http://www.w3.org/1999/xhtml\">\n");
        for (SitemapEntry entry : catalog.entries()) {
            xml.append("  <url>\n    <loc>").append(escape(base + entry.path())).append("</loc>\n");
            if (entry.lastModified() != null) {
                xml.append("    <lastmod>").append(entry.lastModified().truncatedTo(ChronoUnit.SECONDS))
                        .append("</lastmod>\n");
            }
            for (SitemapAlternate alternate : entry.alternates()) {
                xml.append("    <xhtml:link rel=\"alternate\" hreflang=\"").append(escape(alternate.language()))
                        .append("\" href=\"").append(escape(base + alternate.path())).append("\"/>\n");
            }
            xml.append("  </url>\n");
        }
        xml.append("</urlset>\n");
        return ResponseEntity.ok().contentType(XML).body(xml.toString());
    }

    /**
     * @param request the request; its context path prefixes the disallowed paths.
     * @return the robots rules with the address of the sitemap.
     */
    @GetMapping(ROBOTS_PATH)
    public ResponseEntity<String> robots(final HttpServletRequest request) {
        String contextPath = request.getContextPath();
        StringBuilder text = new StringBuilder();
        rules.comments().forEach(comment -> text.append("# ").append(comment).append('\n'));
        text.append("User-agent: *\n");
        if (rules.crawlDelay() != null) {
            text.append("Crawl-delay: ").append(rules.crawlDelay().toSeconds()).append('\n');
        }
        rules.disallowed().forEach(path -> text.append("Disallow: ").append(contextPath).append(path).append('\n'));
        text.append('\n').append("Sitemap: ").append(baseUrl(request)).append(SITEMAP_PATH).append('\n');
        return ResponseEntity.ok().contentType(TEXT).body(text.toString());
    }

    private String baseUrl(final HttpServletRequest request) {
        if (!publicBaseUrl.isEmpty()) {
            return publicBaseUrl;
        }
        return stripSlash(ServletUriComponentsBuilder.fromContextPath(request).build().toUriString());
    }

    private static String checkedBaseUrl(final String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        String trimmed = stripSlash(value.strip());
        URI uri = URI.create(trimmed);
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!("https".equals(scheme) || "http".equals(scheme)) || uri.getHost() == null || uri.getQuery() != null
                || uri.getFragment() != null) {
            throw new IllegalArgumentException(
                    "torg.sitemap.public-base-url must be an http or https address without query: " + value);
        }
        return trimmed;
    }

    private static String stripSlash(final String value) {
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }

    private static String escape(final String value) {
        StringBuilder escaped = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '&' -> escaped.append("&amp;");
                case '<' -> escaped.append("&lt;");
                case '>' -> escaped.append("&gt;");
                case '"' -> escaped.append("&quot;");
                case '\'' -> escaped.append("&apos;");
                default -> escaped.append(c);
            }
        }
        return escaped.toString();
    }
}
