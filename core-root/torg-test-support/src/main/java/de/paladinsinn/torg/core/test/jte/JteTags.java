/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.test.jte;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Reads the HTML tags of a JTE source in their order. It skips comments, scripts, and styles, and it reads Java code only
 * for the content blocks {@code @`…`} in it, so quotes, {@code <}, and {@code >} in expressions do no harm.
 */
final class JteTags {
    private static final Pattern COMMENT = Pattern.compile("<%--.*?--%>|<!--.*?-->", Pattern.DOTALL);
    private static final Pattern NO_TOKEN = Pattern.compile("[^A-Za-z0-9_-]+");
    private static final Set<String> RAW_ELEMENTS = Set.of("script", "style");
    /** The directives whose Java code ends with the line instead of a parenthesis. */
    private static final Set<String> LINE_DIRECTIVES = Set.of("param", "import");
    private static final char END_OF_FILE = '\0';

    private final String file;
    private final String source;
    private final List<Tag> tags = new ArrayList<>();
    private int position;

    /**
     * An opening or a closing tag.
     *
     * @param name       the name of the element in lower case.
     * @param closing    whether it is a closing tag.
     * @param attributes the attributes with their source, without the quotes; a missing value is empty.
     * @param start      the index of the {@code <}.
     * @param end        the index behind the {@code >}.
     */
    record Tag(String name, boolean closing, Map<String, String> attributes, int start, int end) {
        /**
         * @param attribute the name of an attribute.
         * @return the words of its value, the words in an expression included; empty if it is missing.
         */
        List<String> tokens(final String attribute) {
            return Arrays.asList(NO_TOKEN.split(attributes.getOrDefault(attribute, "")));
        }
    }

    private JteTags(final String file, final String source) {
        this.file = file;
        // Blanks keep every index and every line of the source.
        this.source = COMMENT.matcher(source).replaceAll(comment -> comment.group().replaceAll("\\S", " "));
    }

    /**
     * @param file   the name of the template, for an error.
     * @param source the source of the template.
     * @return its tags.
     */
    static List<Tag> of(final String file, final String source) {
        JteTags reader = new JteTags(file, source);
        reader.html(END_OF_FILE);
        return List.copyOf(reader.tags);
    }

    /**
     * @param source a source.
     * @param index  an index in it.
     * @return the number of the line, starting at 1.
     */
    static int line(final String source, final int index) {
        return 1 + (int) source.substring(0, index).chars().filter(character -> character == '\n').count();
    }

    /** Reads HTML until the end character, which it consumes. */
    private void html(final char end) {
        int start = position;
        while (position < source.length()) {
            char character = source.charAt(position);
            if (character == end) {
                position++;
                return;
            }
            if (character == '<' && isTag()) {
                tag();
            } else if (!code()) {
                position++;
            }
        }
        if (end != END_OF_FILE) {
            throw unfinished(start);
        }
    }

    private boolean isTag() {
        return Character.isLetter(charAt(position + 1))
                || charAt(position + 1) == '/' && Character.isLetter(charAt(position + 2));
    }

    /** Reads an expression or a directive at the position, if there is one. */
    private boolean code() {
        if (source.startsWith("${", position) || source.startsWith("!{", position)
                || source.startsWith("$unsafe{", position)) {
            position = source.indexOf('{', position) + 1;
            java('}');
            return true;
        }
        if (source.charAt(position) != '@') {
            return false;
        }
        int name = ++position;
        while (isNamePart(charAt(position))) {
            position++;
        }
        if (LINE_DIRECTIVES.contains(source.substring(name, position))) {
            java('\n');
        } else if (charAt(position) == '(') {
            position++;
            java(')');
        }
        return true;
    }

    /** Reads Java code until the end character outside of brackets, which it consumes. */
    private void java(final char end) {
        int start = position;
        int depth = 0;
        while (position < source.length()) {
            char character = source.charAt(position++);
            if (character == end && depth == 0) {
                return;
            }
            switch (character) {
                case '"', '\'' -> literal(character);
                case '(', '{', '[' -> depth++;
                case ')', '}', ']' -> depth--;
                case '@' -> {
                    if (charAt(position) == '`') {
                        position++;
                        html('`');
                    }
                }
                default -> {
                    // Every other character is code without a meaning for the tags.
                }
            }
        }
        if (end != '\n') {
            throw unfinished(start);
        }
    }

    private void literal(final char quote) {
        int start = position;
        while (position < source.length()) {
            char character = source.charAt(position++);
            if (character == quote) {
                return;
            }
            if (character == '\\') {
                position++;
            }
        }
        throw unfinished(start);
    }

    private void tag() {
        int start = position++;
        boolean closing = charAt(position) == '/';
        if (closing) {
            position++;
        }
        String name = name();
        Map<String, String> attributes = new LinkedHashMap<>();
        while (charAt(position) != '>') {
            if (position >= source.length()) {
                throw unfinished(start);
            }
            if (isNamePart(source.charAt(position))) {
                attributes.put(name(), value());
            } else if (!code()) {
                position++;
            }
        }
        position++;
        tags.add(new Tag(name, closing, Map.copyOf(attributes), start, position));
        if (!closing && RAW_ELEMENTS.contains(name)) {
            int end = source.toLowerCase(Locale.ROOT).indexOf("</" + name, position);
            position = end < 0 ? source.length() : end;
        }
    }

    private String name() {
        int start = position;
        while (isNamePart(charAt(position))) {
            position++;
        }
        return source.substring(start, position).toLowerCase(Locale.ROOT);
    }

    /** Reads the value of an attribute behind its name. */
    private String value() {
        if (charAt(position) != '=') {
            return "";
        }
        char quote = charAt(++position);
        boolean quoted = quote == '"' || quote == '\'';
        if (quoted) {
            position++;
        }
        int start = position;
        while (position < source.length() && !endsValue(quoted, quote)) {
            if (!code()) {
                position++;
            }
        }
        int end = Math.min(position, source.length());
        if (quoted) {
            position++;
        }
        return source.substring(start, end);
    }

    private boolean endsValue(final boolean quoted, final char quote) {
        char character = source.charAt(position);
        return quoted ? character == quote : character == '>' || Character.isWhitespace(character);
    }

    private static boolean isNamePart(final char character) {
        return Character.isLetterOrDigit(character) || "-_.:".indexOf(character) >= 0;
    }

    private char charAt(final int index) {
        return index < source.length() ? source.charAt(index) : END_OF_FILE;
    }

    private IllegalStateException unfinished(final int start) {
        return new IllegalStateException(file + ":" + line(source, start) + ": unfinished code or tag");
    }
}
