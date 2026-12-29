/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain;

import java.time.LocalDate;
import java.util.Objects;

/**
 * The copy of the campaign of the DCIS in Core Earth News (ADR-065). It holds only what CEN needs: the current Core
 * Earth Date (CED), which leads the calendars and dates the objects that arrive without a CED of their own. There is
 * exactly one campaign (ADR-062).
 *
 * @param slug    the slug of the campaign.
 * @param version the version of the campaign in the DCIS; it orders the events.
 * @param ced     the current Core Earth Date, a day of the game world without a time zone.
 */
public record Campaign(String slug, int version, LocalDate ced) {
    /** The slug of the one campaign; it never changes. */
    public static final String ONLY_SLUG = "delphi-council";
    /** The default CED: it applies until the first event of the campaign arrives. */
    public static final LocalDate START = LocalDate.of(2017, 4, 2);

    /**
     * Checks that the slug and the CED are there.
     */
    public Campaign {
        Objects.requireNonNull(slug, "slug");
        Objects.requireNonNull(ced, "ced");
    }
}
