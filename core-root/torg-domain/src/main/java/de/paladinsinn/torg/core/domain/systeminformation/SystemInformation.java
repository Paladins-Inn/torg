/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.domain.systeminformation;

import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * A system information (ADR-059): a message of the administrators that the applications show as a fixed bar above the
 * content of every page. It has one Markdown text per language, an optional time window, and a state. At most one
 * message is current; replaced and deleted messages stay stored as old messages.
 *
 * <p>All timestamps are normalised to UTC with a precision of seconds. The texts are keyed by the ISO 639 language code
 * in lower case and are an unmodifiable copy in the order of the given map.</p>
 */
@Getter
@ToString
@EqualsAndHashCode(of = "id")
public class SystemInformation {
    /** The longest author name that is stored; longer names are cut. */
    public static final int MAX_AUTHOR_LENGTH = 200;

    /** The identity of the message. */
    private final UUID id;
    /** The Markdown texts by language code, for example {@code en} and {@code de}. */
    private final Map<String, String> texts;
    /** The start of the time window; {@code null} shows the message at once. */
    private final OffsetDateTime start;
    /** The end of the time window, inclusive; {@code null} shows the message until it is deleted or replaced. */
    private final OffsetDateTime end;
    /** Current or archived. */
    private final SystemInformationStatus status;
    /** When the message was created. */
    private final OffsetDateTime created;
    /** When the message was changed last. */
    private final OffsetDateTime modified;
    /** When the message stopped being current; {@code null} for the current message. */
    private final OffsetDateTime archived;
    /** The version for optimistic locking; {@code null} before the first save. */
    private final Long version;
    /**
     * The display name of the creator, after a change of the last editor; {@code null} for messages that were stored
     * before the author was recorded.
     */
    private final String author;

    // Explicit constructor: it copies the texts and normalises the timestamps, which Lombok cannot express.
    @Builder(toBuilder = true)
    private SystemInformation(final UUID id, final Map<String, String> texts, final OffsetDateTime start,
                              final OffsetDateTime end, final SystemInformationStatus status,
                              final OffsetDateTime created, final OffsetDateTime modified,
                              final OffsetDateTime archived, final Long version,
                              final String author) {
        this.id = id;
        this.texts = texts == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(texts));
        this.start = utc(start);
        this.end = utc(end);
        this.status = status == null ? SystemInformationStatus.CURRENT : status;
        this.created = utc(created);
        this.modified = utc(modified);
        this.archived = utc(archived);
        this.version = version;
        this.author = author == null || author.isBlank() ? null
                : author.strip().substring(0, Math.min(author.strip().length(), MAX_AUTHOR_LENGTH));
    }

    /**
     * @param value a timestamp, may be {@code null}.
     * @return the same instant in UTC, truncated to seconds; {@code null} for {@code null}.
     */
    public static OffsetDateTime utc(final OffsetDateTime value) {
        return value == null ? null : value.withOffsetSameInstant(ZoneOffset.UTC).truncatedTo(ChronoUnit.SECONDS);
    }

    /** @return {@code true} for the current message. */
    public boolean isCurrent() {
        return status == SystemInformationStatus.CURRENT;
    }

    /**
     * @param now the time to check.
     * @return {@code true} if the message is current and {@code now} lies in its time window; the start and the end
     * belong to the window.
     */
    public boolean isShownAt(final OffsetDateTime now) {
        return isCurrent()
                && (start == null || !now.isBefore(start))
                && (end == null || !now.isAfter(end));
    }

    /**
     * @param otherStart the start of another window, may be {@code null}.
     * @param otherEnd   the end of the other window, may be {@code null}.
     * @return {@code true} if both windows start and end at the same instants (compared in seconds).
     */
    public boolean hasWindow(final OffsetDateTime otherStart, final OffsetDateTime otherEnd) {
        return sameInstant(start, utc(otherStart)) && sameInstant(end, utc(otherEnd));
    }

    /**
     * Chooses the language of the text to show.
     *
     * @param language        the requested language code, may be {@code null}.
     * @param defaultLanguage the default language code.
     * @return the requested language if it has a text, else the default language if it has a text, else empty.
     */
    public Optional<String> languageFor(final String language, final String defaultLanguage) {
        if (language != null && texts.containsKey(language)) {
            return Optional.of(language);
        }
        return texts.containsKey(defaultLanguage) ? Optional.of(defaultLanguage) : Optional.empty();
    }

    /**
     * @param language        the requested language code, may be {@code null}.
     * @param defaultLanguage the default language code.
     * @return the text in the requested language, else in the default language, else empty.
     */
    public Optional<String> textFor(final String language, final String defaultLanguage) {
        return languageFor(language, defaultLanguage).map(texts::get);
    }

    private static boolean sameInstant(final OffsetDateTime left, final OffsetDateTime right) {
        if (left == null || right == null) {
            return Objects.equals(left, right);
        }
        return left.isEqual(right);
    }
}
