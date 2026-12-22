/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.article;

import com.vladsch.flexmark.html.HtmlRenderer;
import com.vladsch.flexmark.parser.Parser;
import com.vladsch.flexmark.parser.ParserEmulationProfile;
import com.vladsch.flexmark.util.data.MutableDataSet;
import org.owasp.html.HtmlPolicyBuilder;
import org.owasp.html.PolicyFactory;

import java.util.regex.Pattern;

/**
 * Renders the plain Markdown of an article to sanitised HTML (ADR-054). It uses flexmark-java with the CommonMark
 * emulation profile, as the Torg markup pipeline does, but knows no Torg tokens, entity references, or censoring. The
 * OWASP sanitiser removes everything that the policy does not name, so the templates only receive safe HTML.
 */
public final class ArticleRenderer {
    private static final Pattern BULLET_POINT = Pattern.compile("^• ", Pattern.MULTILINE);
    private static final PolicyFactory POLICY = new HtmlPolicyBuilder()
            .allowElements("p", "br", "hr", "h1", "h2", "h3", "h4", "h5", "h6", "ul", "ol", "li", "strong", "b", "em",
                    "i", "u", "s", "del", "sub", "sup", "pre", "code", "blockquote", "a", "span", "table", "thead",
                    "tbody", "tr", "td", "th")
            .allowUrlProtocols("https", "http", "mailto")
            .allowAttributes("href").onElements("a")
            .allowAttributes("title").onElements("a", "span")
            .allowAttributes("start").matching(Pattern.compile("[0-9]+")).onElements("ol")
            .allowAttributes("colspan").matching(Pattern.compile("[0-9]+")).onElements("td", "th")
            .toFactory();

    private final Parser parser;
    private final HtmlRenderer renderer;

    /** Creates the renderer. */
    // Explicit constructor: the parser and renderer are built from their configuration, which Lombok cannot express.
    public ArticleRenderer() {
        var options = new MutableDataSet().setFrom(ParserEmulationProfile.COMMONMARK);
        this.parser = Parser.builder(options).build();
        this.renderer = HtmlRenderer.builder(options).build();
    }

    /**
     * Renders Markdown to sanitised HTML.
     *
     * @param markdown the raw article text, may be {@code null}
     * @return the sanitised HTML, empty for a missing or empty text
     */
    public String render(final String markdown) {
        if (markdown == null || markdown.isEmpty()) {
            return "";
        }
        String normalized = BULLET_POINT.matcher(markdown).replaceAll("- ");
        return POLICY.sanitize(renderer.render(parser.parse(normalized)));
    }
}
