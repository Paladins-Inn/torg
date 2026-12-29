/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.registry;

import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * A binding pattern of an AMQP topic exchange (ADR-003). The words of a pattern are separated by dots. The word
 * {@code *} matches exactly one word of the routing key, and the word {@code #} matches zero or more words. Every other
 * word matches only itself. The broker applies the same patterns to the queue bindings; the consumer applies them
 * again (defence in depth, and for runs without a broker).
 *
 * <p>The module accepts only words of lower-case letters, digits, and hyphens next to {@code *} and {@code #}. A word
 * such as {@code a*} is a configuration error, although RabbitMQ would read it as a literal word.</p>
 *
 * @param pattern the pattern as configured, for example {@code dcis.mission.*} or {@code dcis.#}
 */
public record RoutingKeyPattern(String pattern) {
    private static final Pattern WORD = Pattern.compile("[a-z0-9-]+|\\*|#");
    /** Possessive, so a long input needs neither a deep stack nor backtracking. */
    private static final Pattern ROUTING_KEY = Pattern.compile("[a-z0-9-]++(?:\\.[a-z0-9-]++)++");

    /**
     * Checks the syntax of the pattern.
     *
     * @param pattern the pattern
     * @throws IllegalArgumentException if a word is empty or not allowed
     */
    public RoutingKeyPattern {
        Objects.requireNonNull(pattern, "pattern");
        for (String word : pattern.split("\\.", -1)) {
            if (!WORD.matcher(word).matches()) {
                throw new IllegalArgumentException("Invalid routing key pattern '" + pattern
                        + "': each word must be '*', '#', or consist of a-z, 0-9, and '-'.");
            }
        }
    }

    /**
     * Checks whether a routing key matches any of the patterns.
     *
     * @param patterns   the patterns
     * @param routingKey the routing key; {@code null} matches nothing
     * @return {@code true} if at least one pattern matches
     */
    public static boolean anyMatches(final List<RoutingKeyPattern> patterns, final String routingKey) {
        for (RoutingKeyPattern pattern : patterns) {
            if (pattern.matches(routingKey)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Checks the syntax of a routing key of an event type: at least two words of lower-case letters, digits, and
     * hyphens, without wildcards.
     *
     * @param routingKey the routing key
     * @return {@code true} if the routing key is valid
     */
    public static boolean isValidRoutingKey(final String routingKey) {
        return routingKey != null && ROUTING_KEY.matcher(routingKey).matches();
    }

    /**
     * Checks whether the routing key matches this pattern with the semantics of a topic exchange.
     *
     * @param routingKey the routing key; {@code null} matches nothing
     * @return {@code true} if the routing key matches
     */
    public boolean matches(final String routingKey) {
        if (routingKey == null) {
            return false;
        }
        String[] words = pattern.split("\\.", -1);
        String[] key = routingKey.split("\\.", -1);
        // matched[i][j]: the first i words of the pattern match the first j words of the key.
        boolean[][] matched = new boolean[words.length + 1][key.length + 1];
        matched[0][0] = true;
        for (int i = 1; i <= words.length; i++) {
            String word = words[i - 1];
            boolean hash = "#".equals(word);
            matched[i][0] = hash && matched[i - 1][0];
            for (int j = 1; j <= key.length; j++) {
                if (hash) {
                    matched[i][j] = matched[i - 1][j] || matched[i][j - 1];
                } else {
                    matched[i][j] = matched[i - 1][j - 1] && ("*".equals(word) || word.equals(key[j - 1]));
                }
            }
        }
        return matched[words.length][key.length];
    }

    @Override
    public String toString() {
        return pattern;
    }
}
