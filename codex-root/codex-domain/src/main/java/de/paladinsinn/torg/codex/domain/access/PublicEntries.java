/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.access;

import de.paladinsinn.torg.codex.domain.model.ProductBoundEntry;
import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * The shared rules of the allow-list records of the product-bound areas (ADR-019). A hidden value is {@code null}: an
 * anonymous reader who sees only the purchase teaser gets no value except the identifiers, the name, and the
 * publications, and every text passes {@link PublicText}.
 */
final class PublicEntries {

    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) requires a declared private constructor in a utility class.
    private PublicEntries() {
    }

    /**
     * Decides for an anonymous reader.
     *
     * @param entry  the complete entry
     * @param policy the access rule of the readers
     * @return {@code true} if the reader sees only the purchase teaser, {@code false} if the entry is granted; empty for
     *         an entry without publications, which no reader finds
     */
    static Optional<Boolean> restricted(final ProductBoundEntry entry, final CatalogAccessPolicy policy) {
        Objects.requireNonNull(entry, "entry");
        AccessDecision decision = policy.decide(entry, OwnedProducts.anonymous());
        return decision == AccessDecision.UNASSIGNED ? Optional.empty()
                : Optional.of(decision != AccessDecision.GRANTED);
    }

    /**
     * Returns the codex ids of the publications of an entry.
     *
     * @param entry the entry
     * @return the codex ids, sorted
     */
    static List<String> publications(final ProductBoundEntry entry) {
        return entry.productCodexIds().stream().sorted().toList();
    }

    /**
     * Returns a text as an anonymous reader sees it.
     *
     * @param restricted whether the reader sees only the teaser
     * @param source     the source text; may be {@code null}
     * @return the text, or {@code null} if hidden, empty, or censored by a condition
     */
    static String text(final boolean restricted, final String source) {
        return restricted ? null : PublicText.of(source);
    }

    /**
     * Returns a value as an anonymous reader sees it.
     *
     * @param restricted whether the reader sees only the teaser
     * @param value      the value; may be {@code null}
     * @param <T>        the type of the value
     * @return the value, or {@code null} if hidden
     */
    static <T> T value(final boolean restricted, final T value) {
        return restricted ? null : value;
    }

    /**
     * Returns the name of a clearance level as an anonymous reader sees it.
     *
     * @param restricted whether the reader sees only the teaser
     * @param level      the clearance level; may be {@code null}
     * @return the name of the level, or {@code null} for none or if hidden
     */
    static String clearance(final boolean restricted, final ClearanceLevel level) {
        return restricted || level == null ? null : level.name();
    }

    /**
     * Returns a set of identifiers, such as slugs, sorted.
     *
     * @param restricted whether the reader sees only the teaser
     * @param values     the values; may be {@code null}
     * @return the non-blank values, sorted; {@code null} if hidden
     */
    static List<String> sorted(final boolean restricted, final Collection<String> values) {
        if (restricted) {
            return null;
        }
        return values == null ? List.of() : values.stream().filter(Objects::nonNull).filter(value -> !value.isBlank())
                .sorted().toList();
    }

    /**
     * Returns a list of texts in their order; censored texts are left out.
     *
     * @param restricted whether the reader sees only the teaser
     * @param values     the source texts; may be {@code null}
     * @return the public texts; {@code null} if hidden
     */
    static List<String> texts(final boolean restricted, final List<String> values) {
        if (restricted) {
            return null;
        }
        return values == null ? List.of() : values.stream().map(PublicText::of).filter(Objects::nonNull).toList();
    }

    /**
     * Returns a map of numbers, sorted by key.
     *
     * @param restricted whether the reader sees only the teaser
     * @param values     the values; may be {@code null}
     * @return the entries without {@code null} keys and values; {@code null} if hidden
     */
    static SortedMap<String, Integer> numbers(final boolean restricted, final Map<String, Integer> values) {
        if (restricted) {
            return null;
        }
        SortedMap<String, Integer> copy = new TreeMap<>();
        if (values != null) {
            values.forEach((key, value) -> {
                if (key != null && value != null) {
                    copy.put(key, value);
                }
            });
        }
        return Collections.unmodifiableSortedMap(copy);
    }

    /**
     * Returns a map of texts, sorted by key; censored texts are left out.
     *
     * @param restricted whether the reader sees only the teaser
     * @param values     the source texts by key; may be {@code null}
     * @return the public texts; {@code null} if hidden
     */
    static SortedMap<String, String> textMap(final boolean restricted, final Map<String, String> values) {
        if (restricted) {
            return null;
        }
        SortedMap<String, String> copy = new TreeMap<>();
        if (values != null) {
            values.forEach((key, value) -> {
                String text = PublicText.of(value);
                if (key != null && text != null) {
                    copy.put(key, text);
                }
            });
        }
        return Collections.unmodifiableSortedMap(copy);
    }

    /**
     * Returns the references to other entries that an anonymous reader may read, in their order.
     *
     * @param restricted whether the reader sees only the teaser of the referencing entry
     * @param ids        the referenced ids; may be {@code null}
     * @param granted    whether an anonymous reader may read the referenced entry
     * @return the granted references; {@code null} if hidden
     */
    static List<UUID> granted(final boolean restricted, final List<UUID> ids, final Predicate<UUID> granted) {
        if (restricted) {
            return null;
        }
        return ids == null ? List.of() : ids.stream().filter(Objects::nonNull).filter(granted).distinct().toList();
    }
}
