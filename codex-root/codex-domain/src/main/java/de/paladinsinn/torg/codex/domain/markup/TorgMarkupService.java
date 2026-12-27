/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.markup;

import lombok.RequiredArgsConstructor;
import org.owasp.html.HtmlPolicyBuilder;
import org.owasp.html.PolicyFactory;

import java.util.Set;
import java.util.regex.Pattern;

@RequiredArgsConstructor
public class TorgMarkupService {
    /**
     * A language tag after BCP 47 for the attribute {@code lang}: a language of two or three letters and up to eight
     * subtags of two to eight letters or digits, for example {@code de}, {@code en-GB}, or {@code sr-Latn}. The
     * quantifiers are bounded and possessive, so the matcher neither backtracks nor recurses per subtag. The same rule
     * lives in {@code ArticleRenderer of torg-content}; the module rules forbid a shared constant, so both copies MUST stay identical.
     */
    private static final Pattern LANGUAGE_TAG = Pattern.compile("[A-Za-z]{2,3}+(?:-[A-Za-z0-9]{2,8}+){0,8}+");
    /** The longest accepted language tag; a longer value is dropped before the pattern sees it (BCP 47, 4.4.1). */
    private static final int LANGUAGE_TAG_MAX_LENGTH = 35;

    private static final PolicyFactory CATALOG_HTML = new HtmlPolicyBuilder()
            .allowElements("p", "br", "hr", "h1", "h2", "h3", "h4", "h5", "h6",
                    "ul", "ol", "li", "strong", "b", "em", "i", "u", "s", "del", "sub", "sup",
                    "pre", "code", "blockquote", "q", "div", "a", "span", "img", "table", "thead", "tbody", "tr", "td",
                    "th")
            .allowUrlProtocols("https", "http", "mailto")
            .allowAttributes("href").onElements("a")
            .allowAttributes("title").onElements("a", "span")
            .allowAttributes("start").matching(Pattern.compile("[0-9]+")).onElements("ol")
            .allowAttributes("class").matching(Pattern.compile("entity-ref entity-ref-[a-z-]+")).onElements("a")
            .allowAttributes("class").matching(Pattern.compile("game-token game-token-[a-z0-9-]+")).onElements("span")
            // The accessible name of a game token (A11Y-24): the icon is a CSS background, so the span is an image.
            .allowAttributes("role").matching(Pattern.compile("img")).onElements("span")
            .allowAttributes("aria-label").onElements("span")
            // A change of language inside the content (WCAG 3.1.2), for example [HTML:<span lang="de">Danke</span>].
            .allowAttributes("lang").matching(TorgMarkupService::languageTag).onElements("span", "div", "p", "blockquote", "q")
            .allowAttributes("class").matching(Pattern.compile("entity-block(?: entity-block-[a-z-]+)?(?: entity-block-locked)?")).onElements("table")
            .allowAttributes("colspan").matching(Pattern.compile("[0-9]+")).onElements("td", "th")
            // Catalog images are restricted to local static assets so content cannot load external resources.
            // Possessive quantifiers keep the match free of recursion, so a long path cannot overflow the stack.
            .allowAttributes("src").matching(Pattern.compile("/static/(?:[A-Za-z0-9_-]++/)*+[A-Za-z0-9_-]++\\.(?:svg|webp|png)")).onElements("img")
            .allowAttributes("class").matching(Pattern.compile("icon|inline-image-small")).onElements("img")
            .allowAttributes("alt").onElements("img")
            .toFactory();

    private final ConditionalBlockProcessor conditionalProcessor;
    private final EntityReferenceProcessor entityProcessor;
    private final RawHtmlProcessor rawHtmlProcessor;
    private final EntityBlockProcessor entityBlockProcessor;
    private final GameTokenProcessor gameTokenProcessor;
    private final MarkdownProcessor markdownProcessor;

    /**
     * Renders markup in its required processing order.
     *
     * @param rawText the markup to render
     * @param ownedProducts the owned product identifiers
     * @return the rendered HTML
     */
    public String render(String rawText, Set<String> ownedProducts) {
        if (rawText == null || rawText.isBlank()) {
            return "";
        }

        String result = rawText;
        result = conditionalProcessor.process(result, ownedProducts);
        result = entityProcessor.process(result);
        result = rawHtmlProcessor.process(result);
        result = entityBlockProcessor.process(result, ownedProducts);
        result = gameTokenProcessor.process(result);
        return CATALOG_HTML.sanitize(markdownProcessor.process(result));
    }

    /**
     * Keeps a valid language tag of the attribute {@code lang}.
     *
     * @param element   the element name
     * @param attribute the attribute name
     * @param value     the attribute value
     * @return the value if it is a language tag of at most {@value #LANGUAGE_TAG_MAX_LENGTH} characters, else
     *         {@code null}, which drops the attribute
     */
    private static String languageTag(final String element, final String attribute, final String value) {
        return value.length() <= LANGUAGE_TAG_MAX_LENGTH && LANGUAGE_TAG.matcher(value).matches() ? value : null;
    }
}
