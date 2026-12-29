/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence.changelog;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/**
 * The model of the fragment {@code torg/database/changelog.jte}.
 *
 * @param available whether the database has the table of Liquibase
 * @param rows      the applied changesets, the last one first
 */
public record ChangelogView(boolean available, List<Row> rows) {
    /** Copies the rows. */
    public ChangelogView {
        rows = List.copyOf(rows);
    }

    /**
     * A row of the table.
     *
     * @param order     the position in the sequence of all changesets
     * @param timestamp the time of the execution in ISO 8601 and UTC
     * @param executed  the time of the execution for the user
     * @param changeset the id of the changeset
     * @param version   the module and the version, or an empty text
     * @param tag       the tag, or an empty text
     */
    public record Row(int order, String timestamp, String executed, String changeset, String version, String tag) {
    }

    /**
     * Builds the model.
     *
     * @param changesets the result of {@link AppliedChangesets#findAll()}
     * @param dateTime   formats a time for the user, for example {@code UserTime::dateTime} of {@code torg-i18n} (ADR-044)
     * @return the model
     */
    public static ChangelogView of(final Optional<List<AppliedChangeset>> changesets,
                                   final Function<Instant, String> dateTime) {
        return new ChangelogView(changesets.isPresent(), changesets.orElse(List.of()).stream()
                .map(changeset -> new Row(changeset.order(), changeset.executed().toString(),
                        dateTime.apply(changeset.executed()), changeset.changeset(), text(changeset.version()),
                        text(changeset.tag())))
                .toList());
    }

    private static String text(final String value) {
        return Optional.ofNullable(value).orElse("");
    }
}
