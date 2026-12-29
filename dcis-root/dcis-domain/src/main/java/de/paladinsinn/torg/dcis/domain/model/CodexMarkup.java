/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.util.Arrays;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Turns the markup of the Torg Codex into text that a reader of the DCIS understands (concept markup syntax): the DCIS has
 * neither the entries behind the references nor the icons of the game tokens. The standard Markdown stays.
 */
public final class CodexMarkup {
    /** {@code [HTML:<br>]}: the text without the tags. */
    private static final Pattern HTML = Pattern.compile("(?i)\\[HTML:([^\\]]*)]");
    private static final Pattern TAG = Pattern.compile("</?[a-zA-Z][^>:]*>|<[a-zA-Z][a-zA-Z0-9]* [^>]*>");
    /** {@code [BLOCK:threat:ape]}: a card of another entry. */
    private static final Pattern BLOCK = Pattern.compile("(?i)\\[BLOCK:[^\\]]*]");
    /** {@code <perk:negation>}: a link to another entry. */
    private static final Pattern REFERENCE = Pattern.compile("<[a-z][a-z-]*:([a-z0-9][a-z0-9-]*)>");
    /** {@code [shock]}: an icon; a Markdown link {@code [text](url)} is none. */
    private static final Pattern TOKEN = Pattern.compile("\\[([A-Za-z][A-Za-z0-9 _-]*)](?![(\\[:])");
    /** Possessive, so many empty lines need neither a deep stack nor backtracking. */
    private static final Pattern EMPTY_LINES = Pattern.compile("\\n(?:[ \\t]*+\\n){2,}+");

    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private CodexMarkup() {
    }

    /**
     * @param source the text of the Torg Codex, may be {@code null}.
     * @return the text without the markup of the Torg Codex; {@code null} if nothing remains.
     */
    public static String readable(final String source) {
        if (source == null) {
            return null;
        }
        String text = HTML.matcher(source).replaceAll(match -> quote(TAG.matcher(match.group(1)).replaceAll("")));
        text = BLOCK.matcher(text).replaceAll("");
        text = REFERENCE.matcher(text).replaceAll(match -> quote(title(match.group(1))));
        text = TOKEN.matcher(text).replaceAll("$1");
        text = EMPTY_LINES.matcher(text).replaceAll("\n\n").strip();
        return text.isEmpty() ? null : text;
    }

    private static String quote(final String text) {
        return Matcher.quoteReplacement(text);
    }

    private static String title(final String slug) {
        return Arrays.stream(slug.split("-+"))
                .map(word -> word.substring(0, 1).toUpperCase(Locale.ROOT) + word.substring(1))
                .collect(Collectors.joining(" "));
    }
}
