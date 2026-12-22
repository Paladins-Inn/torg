/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord.card;

import com.vladsch.flexmark.html2md.converter.FlexmarkHtmlConverter;
import com.vladsch.flexmark.util.data.MutableDataSet;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.TextNode;

import java.util.ArrayList;
import java.util.List;

/**
 * Converts the censored, sanitized HTML of the markup pipeline into Discord Markdown (ADR-038).
 *
 * <p>The input has already passed censoring and the OWASP sanitizer; the converter only changes the presentation:
 * game tokens become {@code [name]}, site-relative links become absolute links to the web reader and tables become
 * code blocks because Discord does not render Markdown tables.</p>
 */
public final class DiscordMarkdownConverter {

    private static final String TOKEN_CLASS_PREFIX = "game-token-";
    private static final String CODE_FENCE = "```";

    private final String publicBaseUrl;
    private final FlexmarkHtmlConverter converter;

    /**
     * @param publicBaseUrl base URL of the web reader without trailing slash, used for site-relative links
     */
    // Explicit constructor: the base URL is normalised while it is stored, which Lombok cannot express.
    public DiscordMarkdownConverter(final String publicBaseUrl) {
        this.publicBaseUrl = publicBaseUrl == null ? "" : publicBaseUrl.strip();
        MutableDataSet options = new MutableDataSet();
        options.set(FlexmarkHtmlConverter.SETEXT_HEADINGS, false);
        options.set(FlexmarkHtmlConverter.OUTPUT_ATTRIBUTES_ID, false);
        this.converter = FlexmarkHtmlConverter.builder(options).build();
    }

    /**
     * Converts sanitized HTML into Discord Markdown.
     *
     * @param html sanitized HTML, may be {@code null}
     * @return Discord Markdown, empty for empty input
     */
    public String convert(final String html) {
        if (html == null || html.isBlank()) {
            return "";
        }
        Document document = Jsoup.parseBodyFragment(html);
        for (Element token : document.select("span.game-token")) {
            token.replaceWith(new TextNode("[" + tokenName(token) + "]"));
        }
        for (Element link : document.select("a[href^=/]")) {
            link.attr("href", publicBaseUrl + link.attr("href"));
        }
        return fenceTables(converter.convert(document.body().html())).strip();
    }

    /**
     * Returns an absolute link to a path of the web reader.
     *
     * @param path site-relative path starting with {@code /}
     * @return absolute URL, or {@code null} when no base URL is configured
     */
    public String absolute(final String path) {
        return publicBaseUrl.isEmpty() ? null : publicBaseUrl + path;
    }

    private static String tokenName(final Element token) {
        String title = token.attr("title").strip();
        if (!title.isEmpty()) {
            return title;
        }
        return token.classNames().stream()
                .filter(name -> name.startsWith(TOKEN_CLASS_PREFIX))
                .map(name -> name.substring(TOKEN_CLASS_PREFIX.length()))
                .findFirst()
                .orElse("token");
    }

    private static String fenceTables(final String markdown) {
        List<String> output = new ArrayList<>();
        boolean inTable = false;
        // The appended empty line closes a table that ends the text.
        for (String line : (markdown + "\n").split("\n", -1)) {
            boolean tableLine = line.stripLeading().startsWith("|");
            if (tableLine && !inTable) {
                output.add(CODE_FENCE);
                inTable = true;
            } else if (!tableLine && inTable) {
                output.add(CODE_FENCE);
                inTable = false;
            }
            output.add(line);
        }
        return String.join("\n", output);
    }
}
