/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.time.OffsetDateTime;
import java.time.Period;
import java.util.Collection;
import java.util.Objects;
import java.util.Set;

/**
 * The maximum lifetimes of the API keys (ADR-061). The maximum depends on the roles of a key: a key with any of the
 * {@link #PRIVILEGED_ROLES} ({@code JUDGE}, {@code ADMIN}, {@code ORGA}) lives at most {@link #privileged()}, every
 * other key, also a key without a role, at most {@link #standard()}. The maximum counts from the time of the creation
 * or of the last change of the key.
 *
 * @param standard   the maximum lifetime of a key with only {@code HANDLER}, {@code COMMANDER}, or no role; default
 *                   two years.
 * @param privileged the maximum lifetime of a key with {@code JUDGE}, {@code ADMIN}, or {@code ORGA}; default three
 *                   months.
 * @author klenkes74
 * @since 2.1.1
 */
public record ApiKeyLifetime(Period standard, Period privileged) {
    /** The roles that make a key privileged. */
    public static final Set<UserRole> PRIVILEGED_ROLES = Set.of(UserRole.JUDGE, UserRole.ADMIN, UserRole.ORGA);
    /** The default maximum lifetime of a key without a privileged role. */
    public static final Period DEFAULT_STANDARD = Period.ofYears(2);
    /** The default maximum lifetime of a key with a privileged role. */
    public static final Period DEFAULT_PRIVILEGED = Period.ofMonths(3);
    /** The default maximum lifetimes. */
    public static final ApiKeyLifetime DEFAULT = new ApiKeyLifetime(DEFAULT_STANDARD, DEFAULT_PRIVILEGED);

    /**
     * Validates the lifetimes.
     *
     * @param standard   the maximum lifetime of a key without a privileged role.
     * @param privileged the maximum lifetime of a key with a privileged role.
     * @throws IllegalArgumentException if a lifetime is zero or negative.
     */
    public ApiKeyLifetime {
        Objects.requireNonNull(standard, "standard");
        Objects.requireNonNull(privileged, "privileged");
        requirePositive(standard, "standard");
        requirePositive(privileged, "privileged");
    }

    /**
     * @param roles the roles of a key; may be {@code null}.
     * @return {@code true} if the roles contain {@code JUDGE}, {@code ADMIN}, or {@code ORGA}.
     */
    public static boolean isPrivileged(final Collection<UserRole> roles) {
        return roles != null && roles.stream().anyMatch(PRIVILEGED_ROLES::contains);
    }

    /**
     * @param roles the roles of a key; may be {@code null}.
     * @return the maximum lifetime of a key with the roles.
     */
    public Period maximum(final Collection<UserRole> roles) {
        return isPrivileged(roles) ? privileged : standard;
    }

    /**
     * @param roles the roles of a key; may be {@code null}.
     * @param from  the time of the creation or of the change of the key.
     * @return the latest expiry that a key with the roles may get at that time.
     */
    public OffsetDateTime latestExpiry(final Collection<UserRole> roles, final OffsetDateTime from) {
        return from.plus(maximum(roles));
    }

    private static void requirePositive(final Period period, final String name) {
        if (period.isZero() || period.isNegative()) {
            throw new IllegalArgumentException("The maximum lifetime " + name + " must be positive: " + period);
        }
    }
}
