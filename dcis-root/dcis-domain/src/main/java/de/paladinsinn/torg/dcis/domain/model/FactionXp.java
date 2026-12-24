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

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * The XP account of a faction: the XP balance that the ratings of decision points book and that judges, orgas, and
 * admins set directly (ADR-062).
 *
 * <p>Immutable; state changes return modified copies. The account is part of the faction data object but has a version
 * of its own, so a change of the faction and a booking never conflict. A faction without a stored account has the
 * balance {@code 0}.</p>
 *
 * @author klenkes74
 * @since 2.1.1
 */
@Getter
@Builder(toBuilder = true)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@EqualsAndHashCode(of = "faction")
@ToString(of = {"faction", "slug", "balance", "version"})
public class FactionXp {
    /** The highest balance that a direct change may set; the lowest is {@code 0}. */
    public static final int MAX_BALANCE = 10_000_000;

    /** The id of the faction. */
    private final UUID faction;
    /** The slug of the faction, for display and lookups. */
    private final String slug;
    /** The XP balance. */
    private final int balance;
    /** The version of the stored account for optimistic locking; {@code null} while the account is not stored. */
    private final Integer version;
    /** The time of the last change; {@code null} while the account is not stored. */
    private final OffsetDateTime modified;

    /**
     * @param faction the id of the faction.
     * @param slug    the slug of the faction.
     * @return the account of a faction that has no stored account yet: balance {@code 0}, no version.
     */
    public static FactionXp empty(final UUID faction, final String slug) {
        return FactionXp.builder()
                .faction(Objects.requireNonNull(faction, "faction"))
                .slug(slug)
                .balance(0)
                .build();
    }

    /**
     * There are no negative XP (decision F45): neither a booking nor a direct change may make a balance negative.
     *
     * @param xp the XP to add; negative to remove XP.
     * @return {@code true} if the balance after the booking is {@code 0} or more.
     */
    public boolean canBook(final int xp) {
        return (long) balance + xp >= 0;
    }

    /**
     * @param xp    the XP to add; negative to remove XP.
     * @param clock the clock to read the time of the booking from.
     * @return the booked copy of this account.
     */
    public FactionXp book(final int xp, final Clock clock) {
        return withBalance(balance + xp, clock);
    }

    /**
     * @param newBalance the new balance.
     * @param clock      the clock to read the time of the change from.
     * @return the changed copy of this account.
     */
    public FactionXp withBalance(final int newBalance, final Clock clock) {
        return toBuilder().balance(newBalance).modified(OffsetDateTime.now(clock)).build();
    }
}
