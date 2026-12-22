/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.markup;

import com.vladsch.flexmark.html.HtmlRenderer;
import com.vladsch.flexmark.parser.Parser;
import com.vladsch.flexmark.parser.ParserEmulationProfile;
import com.vladsch.flexmark.util.data.MutableDataSet;

import java.util.regex.Pattern;

public class MarkdownProcessor {

    private static final Pattern BULLET_POINT = Pattern.compile("^• ", Pattern.MULTILINE);

    private final Parser parser;
    private final HtmlRenderer renderer;

    // Explicit constructor: it builds the Flexmark parser and renderer from shared options, which Lombok cannot express.
    public MarkdownProcessor() {
        var options = new MutableDataSet().setFrom(ParserEmulationProfile.COMMONMARK);
        parser = Parser.builder(options).build();
        renderer = HtmlRenderer.builder(options).build();
    }

    /**
     * Renders Markdown markup to HTML.
     *
     * @param text the Markdown text to render
     * @return the rendered HTML
     */
    public String process(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }

        String normalized = BULLET_POINT.matcher(text).replaceAll("- ");
        var document = parser.parse(normalized);
        return renderer.render(document);
    }
}
