/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence.history.web;

import de.paladinsinn.torg.core.persistence.history.FieldChange;

import java.text.NumberFormat;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The changed values of one history entry for the fragment {@code torg/history/changes.jte} (ADR-066).
 *
 * @param t             the texts.
 * @param previousKnown whether the values before the change are known.
 * @param rows          the changed fields that the reader may see.
 */
public record ChangesView(HistoryTexts t, boolean previousKnown, List<Row> rows) {
    /** The name of the view. */
    public static final String VIEW = "torg/history/changes";

    /** Stands for a former value that the reader may not see, so that it does not look like an empty one. */
    public static final Object NOT_SHOWN = NotShown.VALUE;

    /** The type of {@link #NOT_SHOWN}. */
    private enum NotShown {
        VALUE
    }

    /**
     * @param t             the texts.
     * @param previousKnown whether the values before the change are known.
     * @param changes       the changes that the reader may see, in types of the JDK ({@link FieldChange}).
     * @param labels        the labels of the application.
     * @param times         formats a time in the zone of the reader.
     * @return the view.
     */
    public static ChangesView of(final HistoryTexts t, final boolean previousKnown, final List<FieldChange> changes,
                                 final ChangeLabels labels, final Function<Instant, String> times) {
        Values values = new Values(t, labels, times);
        return new ChangesView(t, previousKnown, changes.stream().map(change -> new Row(labels.field(change.field()),
                values.items(change.field(), change.oldValue()), values.items(change.field(), change.newValue())))
                .toList());
    }

    /**
     * A changed field.
     *
     * @param field  the label.
     * @param before the values before the change; empty for an empty field.
     * @param after  the values after the change; empty for an empty field.
     */
    public record Row(String field, List<String> before, List<String> after) {
    }

    /**
     * Formats values.
     *
     * @param t      the texts.
     * @param labels the labels of the application.
     * @param times  formats a time.
     */
    private record Values(HistoryTexts t, ChangeLabels labels, Function<Instant, String> times) {
        private List<String> items(final String path, final Object value) {
            return switch (value) {
                case null -> List.of();
                case NotShown ignored -> List.of(t.text("history.value.not-shown"));
                case Collection<?> collection -> collection.stream().map(item -> text(path, item)).toList();
                default -> List.of(text(path, value));
            };
        }

        private String text(final String path, final Object value) {
            if (value instanceof Map<?, ?> embedded) {
                return embedded.entrySet().stream().filter(entry -> Objects.nonNull(entry.getValue())).map(entry -> {
                    String inner = path + "." + entry.getKey();
                    return labels.field(inner) + ": " + text(inner, entry.getValue());
                }).collect(Collectors.joining("; "));
            }
            return labels.value(path, value).orElseGet(() -> plain(value));
        }

        private String plain(final Object value) {
            return switch (value) {
                case Boolean flag -> t.text(flag ? "history.value.yes" : "history.value.no");
                case Instant time -> times.apply(time);
                case OffsetDateTime time -> times.apply(time.toInstant());
                case Number number -> NumberFormat.getInstance(t.locale()).format(number);
                default -> value.toString();
            };
        }
    }
}
