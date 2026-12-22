/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.templates;

import java.util.ArrayList;
import java.util.List;

/**
 * Splits the Discord Markdown of {@link TextRenderer} into parts of at most 2000 characters ({@code content} limit of
 * a Discord message).
 * <p>
 * It splits at block boundaries first, then at line breaks, and only then inside a line. A part that ends inside a
 * code block closes the fence, and the next part opens it again; the fence characters count towards the limit.
 * Inside a line it prefers a space outside inline code, emphasis, and links, never cuts after a lone backslash or
 * inside a surrogate pair, and falls back to a hard cut only for a single construct longer than the limit. Code
 * content is neutralised by {@link TextRenderer}, so even a hard cut cannot activate a mention or end a fence.
 */
public final class DiscordParts {
    /** The longest content of a Discord message. */
    public static final int LIMIT = 2000;
    /** The shortest limit: room for a closing and an opening fence and some content. */
    static final int MIN_LIMIT = 16;
    private static final String FENCE = "```";

    // Explicit constructor: utility class; private constructor prevents instances.
    private DiscordParts() {
    }

    /** @return the parts of the blocks, each at most {@code limit} characters long */
    public static List<String> split(List<String> blocks, int limit) {
        if (limit < MIN_LIMIT) {
            throw new IllegalArgumentException("limit must be at least " + MIN_LIMIT);
        }
        var packer = new Packer(limit);
        for (var block : blocks) {
            var separator = "\n\n";
            for (var line : block.split("\n", -1)) {
                packer.add(separator, line);
                separator = "\n";
            }
        }
        return packer.finish();
    }

    /** Packs lines into parts and keeps track of the open code block. */
    private static final class Packer {
        private final int limit;
        private final List<String> parts = new ArrayList<>();
        private final StringBuilder current = new StringBuilder();
        private String openFence;
        private String closeFence;
        /** The length of the part before the opening fence, if that fence is its last line; else {@code -1}. */
        private int beforeOpening = -1;

        // Explicit constructor: nested helper with computed state.
        private Packer(int limit) {
            this.limit = limit;
        }

        private void add(String separator, String line) {
            var fence = fencePrefix(line);
            var closing = openFence != null && fence != null;
            // Inside a code block a piece must fit into a part between an opening and a closing fence.
            var budget = openFence == null || closing ? limit : limit - closeFence.length() - openFence.length() - 2;
            var pieces = line.length() <= budget ? List.of(line)
                    : openFence != null ? cutCode(line, budget) : cutText(line, budget);
            // The closing fence that a flush adds must still fit: reserved inside a code block and for its opening line.
            var tail = closing ? 0 : openFence != null ? closeFence.length() + 1
                    : fence != null ? fence.length() + FENCE.length() + 1 : 0;
            for (var piece : pieces) {
                if (!current.isEmpty() && current.length() + separator.length() + piece.length() + tail > limit) {
                    flush();
                }
                var before = current.length();
                if (!current.isEmpty()) {
                    current.append(separator);
                }
                current.append(piece);
                beforeOpening = fence != null && openFence == null ? before : -1;
                separator = "\n";
            }
            if (fence != null) {
                if (openFence == null) {
                    openFence = line;
                    closeFence = fence + FENCE;
                } else {
                    openFence = null;
                }
            }
        }

        private void flush() {
            if (beforeOpening >= 0) {
                // The part ends with the opening fence: move the whole code block to the next part.
                current.setLength(beforeOpening);
            } else if (openFence != null) {
                current.append('\n').append(closeFence);
            }
            parts.add(current.toString());
            current.setLength(0);
            beforeOpening = -1;
            if (openFence != null) {
                current.append(openFence);
            }
        }

        private List<String> finish() {
            if (!current.isEmpty()) {
                parts.add(current.toString());
            }
            return parts;
        }
    }

    /**
     * @return the prefix of a fence line, such as {@code "> "} or {@code "  "}, or {@code null} if the line is no fence;
     *         outside code only fences have unescaped backticks at the end of a line, and code has no backtick runs
     */
    static String fencePrefix(String line) {
        if (!line.endsWith(FENCE)) {
            return null;
        }
        var prefix = line.substring(0, line.length() - FENCE.length());
        return prefix.chars().allMatch(c -> " >-.0123456789".indexOf(c) >= 0) ? prefix : null;
    }

    /** Cuts a line of code: anywhere, but not inside a surrogate pair. */
    private static List<String> cutCode(String line, int budget) {
        var cuts = new ArrayList<String>();
        var rest = line;
        while (rest.length() > budget) {
            var end = Character.isHighSurrogate(rest.charAt(budget - 1)) ? budget - 1 : budget;
            cuts.add(rest.substring(0, end));
            rest = rest.substring(end);
        }
        cuts.add(rest);
        return cuts;
    }

    /** Cuts a line of Discord Markdown at safe positions. */
    private static List<String> cutText(String line, int budget) {
        var cuts = new ArrayList<String>();
        var rest = line;
        while (rest.length() > budget) {
            var end = safeCut(rest, budget);
            cuts.add(rest.substring(0, end));
            rest = rest.substring(end);
        }
        cuts.add(rest);
        return cuts;
    }

    /**
     * Scans the tokens of the line as {@link TextRenderer} writes them: escape pairs, inline code between {@code ``},
     * emphasis, strong emphasis, and links. A position is safe outside all of them.
     *
     * @param text   the line, longer than {@code budget}
     * @param budget the longest part
     * @return the last safe position after a space, else the last safe position, else the last token boundary
     */
    static int safeCut(String text, int budget) {
        var code = false;
        var strong = false;
        var emphasis = false;
        var link = false;
        var safeSpace = 0;
        var safe = 0;
        var boundary = 0;
        var i = 0;
        while (i <= budget) {
            if (i > 0) {
                boundary = i;
                if (!code && !strong && !emphasis && !link) {
                    safe = i;
                    if (text.charAt(i - 1) == ' ') {
                        safeSpace = i;
                    }
                }
            }
            var c = text.charAt(i);
            var length = Character.isHighSurrogate(c) || c == '\\' ? 2 : 1;
            if (text.startsWith("``", i)) {
                code = !code;
                length = 2;
            } else if (!code && c != '\\') {
                if (text.startsWith("**", i)) {
                    strong = !strong;
                    length = 2;
                } else if (c == '*') {
                    emphasis = !emphasis;
                } else if (c == '[') {
                    link = true;
                } else if (c == ')') {
                    link = false;
                }
            }
            i += length;
        }
        return safeSpace > 0 ? safeSpace : safe > 0 ? safe : boundary;
    }
}
