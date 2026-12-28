/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.Period;
import java.time.ZoneOffset;
import java.util.UUID;

/**
 * The evidence of one consent to the naming of an operative in Core Earth News (ADR-041, data protection concept): who
 * confirmed which declaration, when, and in which language. It keeps the name and the email address of that moment, so
 * it outlives the user profile. Only {@code ADMIN} reads it. {@link #toString()} holds no personal data, because an
 * evidence never appears in a log.
 *
 * @author klenkes74
 * @since 4.2.0
 */
@Getter
@Builder(toBuilder = true)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@EqualsAndHashCode(of = "id")
@ToString(of = {"id", "operative", "declaration"})
public class NewsConsentEvidence {
    /** How long an evidence stays after the deletion of the user profile, before the end of the calendar year counts. */
    public static final Period RETENTION = Period.ofYears(3);

    @Builder.Default
    private final UUID id = UUID.randomUUID();
    /** The id of the operative. */
    private final UUID operative;
    /** The id of the user profile that consented; it stays after the deletion of the profile. */
    private final UUID profile;
    /** The time of the consent. */
    private final OffsetDateTime granted;
    /** The time of the end of the consent or of its renewal; {@code null} while the consent exists. */
    private final OffsetDateTime ended;
    /** The version of the confirmed declaration. */
    private final String declaration;
    /** The ISO 639-1 code of the language in which the user read the declaration. */
    private final String language;
    /** The name of the user profile at the time of the consent. */
    private final String handlerName;
    /** The email address of the user profile at the time of the consent; {@code null} if the profile had none. */
    private final String handlerEmail;
    /** The time of the deletion of the user profile; {@code null} while it exists. */
    private final OffsetDateTime profileDeleted;
    /** The end of the retention; {@code null} while the user profile exists. */
    private final OffsetDateTime deleteAfter;
    /** The time since which an admin holds the deletion of this evidence; {@code null} without a hold. */
    private final OffsetDateTime heldSince;

    /**
     * The end of the retention of the evidences of a user profile: {@link #RETENTION} after its deletion, counted to
     * the end of the calendar year in UTC.
     *
     * @param profileDeleted the time of the deletion of the user profile.
     * @return the first moment after the retention.
     */
    public static OffsetDateTime endOfRetention(final Instant profileDeleted) {
        LocalDate end = LocalDate.ofInstant(profileDeleted, ZoneOffset.UTC).plus(RETENTION);
        return LocalDate.of(end.getYear() + 1, 1, 1).atStartOfDay().atOffset(ZoneOffset.UTC);
    }

    /**
     * @return {@code true} if an admin holds the deletion of this evidence.
     */
    public boolean isHeld() {
        return heldSince != null;
    }
}
