/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain;

import java.time.Instant;
import java.time.Period;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.Objects;
import java.util.Set;

/**
 * The maximum lifetimes of the API keys (ADR-061): a key with any of the privileged roles lives at most
 * {@link #privileged()}, every other key, also a key without a role, at most {@link #standard()}. The maximum counts
 * from the creation or the last change of the key.
 *
 * @param standard        the maximum lifetime of a key without a privileged role.
 * @param privileged      the maximum lifetime of a key with a privileged role.
 * @param privilegedRoles the roles that make a key privileged; {@code family/*} names every role of a family.
 */
public record ApiKeyLifetime(Period standard, Period privileged, Set<String> privilegedRoles) {
    /**
     * Validates the lifetimes.
     *
     * @throws IllegalArgumentException if a lifetime is zero or negative.
     */
    public ApiKeyLifetime {
        requirePositive(Objects.requireNonNull(standard, "standard"), "standard");
        requirePositive(Objects.requireNonNull(privileged, "privileged"), "privileged");
        privilegedRoles = privilegedRoles == null ? Set.of() : Set.copyOf(privilegedRoles);
    }

    /**
     * @param roles the roles of a key; may be {@code null}.
     * @return {@code true} if the roles contain a privileged role.
     */
    public boolean isPrivileged(final Collection<String> roles) {
        return roles != null && roles.stream().filter(Objects::nonNull).anyMatch(this::isPrivilegedRole);
    }

    /** A role is privileged by its name or by its family, configured as {@code <family>/*}. */
    private boolean isPrivilegedRole(final String role) {
        int scope = role.indexOf(RoleCatalogue.SCOPE_SEPARATOR);
        return privilegedRoles.contains(role) || scope > 0
                && privilegedRoles.contains(role.substring(0, scope + 1) + RolePolicy.ANY_SCOPE);
    }

    /**
     * @param roles the roles of a key; may be {@code null}.
     * @return the maximum lifetime of a key with the roles.
     */
    public Period maximum(final Collection<String> roles) {
        return isPrivileged(roles) ? privileged : standard;
    }

    /**
     * @param roles the roles of a key; may be {@code null}.
     * @param from  the time of the creation or the change of the key.
     * @return the latest expiry that a key with the roles may get at that time.
     */
    public Instant latestExpiry(final Collection<String> roles, final Instant from) {
        return from.atOffset(ZoneOffset.UTC).plus(maximum(roles)).toInstant();
    }

    private static void requirePositive(final Period period, final String name) {
        if (period.isZero() || period.isNegative()) {
            throw new IllegalArgumentException("The maximum lifetime " + name + " must be positive: " + period);
        }
    }
}
