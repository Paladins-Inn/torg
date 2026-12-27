/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * The caller of an operative use case.
 *
 * @param name      the principal name, for messages only; it decides no ownership.
 * @param roles     the roles of the caller without {@code ROLE_} prefix (e.g. {@code HANDLER}, {@code ORGA}).
 * @param issuer    the OpenID Connect issuer of the caller; {@code null} if unknown. Together with {@code subject}
 *                  the immutable identity of the caller, which decides the ownership of a user profile (ADR-056).
 * @param subject   the OpenID Connect subject of the caller; {@code null} if unknown.
 * @param profileId the id of the user profile of the caller; {@code null} if the caller has none, for example an
 *                  anonymous caller or a login whose profile could not be stored. It decides the ownership of
 *                  operatives, briefings, reports, and history entries (ADR-056).
 */
public record OperativeCaller(String name, Set<String> roles, String issuer, String subject, UUID profileId) {
    /** Roles that may change every operative. */
    public static final Set<String> PRIVILEGED_ROLES = Set.of("ORGA", "ADMIN");
    /**
     * Stands for a caller without a user profile in searches that are restricted to the data of the caller: no user
     * profile has this id, because the DCIS creates profiles with random ids, so such a search finds nothing.
     */
    public static final UUID NO_PROFILE = new UUID(0L, 0L);

    /**
     * Validates and normalizes the caller.
     *
     * @param name      the principal name.
     * @param roles     the roles of the caller.
     * @param issuer    the OpenID Connect issuer, may be {@code null}.
     * @param subject   the OpenID Connect subject, may be {@code null}.
     * @param profileId the id of the user profile of the caller, may be {@code null}.
     */
    public OperativeCaller {
        Objects.requireNonNull(name, "name");
        roles = roles == null ? Set.of() : Set.copyOf(roles);
    }

    /**
     * A caller without a known OpenID Connect identity and without a user profile.
     *
     * @param name  the principal name.
     * @param roles the roles of the caller.
     */
    // Explicit constructor: it is a record overload that fills the omitted components with null.
    public OperativeCaller(final String name, final Set<String> roles) {
        this(name, roles, null, null, null);
    }

    /**
     * A caller with a user profile but without a known OpenID Connect identity, for example in use cases that decide
     * by the profile only.
     *
     * @param name      the principal name.
     * @param roles     the roles of the caller.
     * @param profileId the id of the user profile of the caller.
     */
    // Explicit constructor: it is a record overload that fills the omitted components with null.
    public OperativeCaller(final String name, final Set<String> roles, final UUID profileId) {
        this(name, roles, null, null, profileId);
    }

    /**
     * @param otherIssuer  an OpenID Connect issuer.
     * @param otherSubject an OpenID Connect subject.
     * @return {@code true} if the caller is signed in and has exactly this immutable identity (ADR-056).
     */
    public boolean hasIdentity(final String otherIssuer, final String otherSubject) {
        return !isAnonymous() && issuer != null && subject != null
                && issuer.equals(otherIssuer) && subject.equals(otherSubject);
    }

    /**
     * @return the caller for requests without authentication (empty name, no roles, no profile).
     */
    public static OperativeCaller anonymous() {
        return new OperativeCaller("", Set.of());
    }

    /**
     * @return {@code true} if the caller is not authenticated.
     */
    public boolean isAnonymous() {
        return name.isEmpty();
    }

    /**
     * @return {@code true} if the caller may change every operative.
     */
    public boolean isPrivileged() {
        return roles.stream().anyMatch(PRIVILEGED_ROLES::contains);
    }

    /**
     * Ownership is decided by the id of the user profile, never by a name (ADR-056). Nobody owns the data of the
     * organisation ({@code null}), for example an operative after the purge of the profile of its owner (ADR-041).
     *
     * @param profile the id of the user profile that owns or controls a data object; {@code null} for the
     *                organisation.
     * @return {@code true} if the caller is signed in and has exactly this user profile.
     */
    public boolean owns(final UUID profile) {
        return !isAnonymous() && profileId != null && profileId.equals(profile);
    }

    /**
     * The identifier of the caller for the logs: the ID of the user profile, never the user name (ADR-022, ADR-056).
     *
     * @return the ID of the user profile as text; {@code anonymous} if the caller is not logged in or has no profile.
     */
    public String logId() {
        return isAnonymous() || profileId == null ? "anonymous" : profileId.toString();
    }

    /**
     * @return the id of the user profile of the caller for searches restricted to the data of the caller; never
     *         {@code null}: {@link #NO_PROFILE} for a caller without a profile, which matches nothing.
     */
    public UUID viewer() {
        return isAnonymous() || profileId == null ? NO_PROFILE : profileId;
    }
}
