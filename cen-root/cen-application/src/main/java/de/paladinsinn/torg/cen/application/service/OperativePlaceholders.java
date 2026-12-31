/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import de.paladinsinn.torg.cen.domain.MarkdownLink;
import de.paladinsinn.torg.cen.domain.OperativeLinks;
import de.paladinsinn.torg.cen.domain.SourceRef;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The operatives of a request to the AI service as placeholders {@code {{opN}}} (ADR-071). The service never sees their
 * links; the answer gets them back from the placeholders, so the rules of the links and of the consents apply (ADR-065).
 */
final class OperativePlaceholders {
    /** A placeholder in a text. */
    static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{\\s*op(\\d+)\\s*}}");
    /** An inline Markdown link that is no image: the text and the address with an optional title. */
    private static final Pattern LINK = Pattern.compile(
            "(?<!!)\\[([^\\]\\n]*)]\\(\\s*<?([^)\\s>]+)>?(?:\\s+\"[^\"]*\")?\\s*\\)");

    private final List<Entry> entries = new ArrayList<>();

    /**
     * @param operative the operative.
     * @param name      the name that the link shows.
     * @param url       the address of the page of the operative in the DCIS.
     * @return the placeholder of the operative.
     */
    String add(final SourceRef operative, final String name, final String url) {
        return add(new Entry(operative, name, url, false));
    }

    private String add(final Entry entry) {
        int known = entries.indexOf(entry);
        if (known >= 0) {
            return placeholder(known);
        }
        entries.add(entry);
        return placeholder(entries.size() - 1);
    }

    private static String placeholder(final int index) {
        return "{{op" + (index + 1) + "}}";
    }

    /**
     * Replaces every inline link to the page of an operative with its placeholder.
     *
     * @param markdown a text.
     * @return the text with placeholders.
     */
    String protect(final String markdown) {
        Matcher links = LINK.matcher(markdown);
        StringBuilder protectedText = new StringBuilder();
        while (links.find()) {
            Optional<SourceRef> operative = OperativeLinks.in(List.of(links.group(2))).stream().findFirst();
            String replacement = operative.map(found -> add(new Entry(found, links.group(1), links.group(2), true)))
                    .orElse(links.group());
            links.appendReplacement(protectedText, Matcher.quoteReplacement(replacement));
        }
        links.appendTail(protectedText);
        return protectedText.toString();
    }

    /**
     * Turns the placeholders of an answer back into links.
     *
     * @param text  the answer.
     * @param links whether the field shows links; a field of plain text gets the names only.
     * @return the text with links.
     * @throws IllegalArgumentException if the answer has a placeholder that the request did not have.
     */
    String restore(final String text, final boolean links) {
        Matcher found = PLACEHOLDER.matcher(text);
        StringBuilder restored = new StringBuilder();
        while (found.find()) {
            int index = Integer.parseInt(found.group(1)) - 1;
            if (index < 0 || index >= entries.size()) {
                throw new IllegalArgumentException("unknown placeholder");
            }
            Entry entry = entries.get(index);
            found.appendReplacement(restored, Matcher.quoteReplacement(text(entry, links)));
        }
        found.appendTail(restored);
        return restored.toString();
    }

    /**
     * A name from the DCIS is escaped like a link of the link picker; a link of the editor keeps its Markdown. A field of
     * plain text gets the name on one line.
     */
    private static String text(final Entry entry, final boolean links) {
        if (!links) {
            return entry.name().strip().replaceAll("\\s+", " ");
        }
        return entry.markdown() ? "[" + entry.name() + "](" + entry.url() + ")" : MarkdownLink.of(entry.name(),
                entry.url());
    }

    /**
     * @return the addresses of the operatives; an answer with their links may link them.
     */
    List<String> urls() {
        return entries.stream().map(Entry::url).toList();
    }

    /**
     * @param text a text.
     * @return whether it holds a placeholder.
     */
    static boolean hasPlaceholder(final String text) {
        return PLACEHOLDER.matcher(text).find();
    }

    /**
     * An operative of the request.
     *
     * @param operative the operative.
     * @param name      the shown name.
     * @param url       the address of its page.
     * @param markdown  whether the name is the text of a link of the editor, already written as Markdown.
     */
    private record Entry(SourceRef operative, String name, String url, boolean markdown) {
    }
}
