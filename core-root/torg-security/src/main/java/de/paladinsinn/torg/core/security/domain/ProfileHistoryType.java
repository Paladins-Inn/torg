/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain;

/**
 * The type of an event in the history of a user profile (ADR-064); stored by name in the column {@code type}, at most 32
 * characters. Each type has the visibility of its events ({@link #defaultVisibility()}, ADR-053): the events of the
 * profile itself and its roles are {@link HistoryVisibility#PUBLIC}; the events of the lock, the lifecycle, the
 * credentials, and the connections are {@link HistoryVisibility#PRIVATE}. A manual entry ({@link #NOTE}) carries the
 * visibility that its author chose.
 */
public enum ProfileHistoryType {
    /** The first login created the profile. */
    CREATED(HistoryVisibility.PUBLIC),
    /** The owner or a manager changed the details. */
    MODIFIED(HistoryVisibility.PUBLIC),
    /** A login brought a new user name. */
    USER_NAME_CHANGED(HistoryVisibility.PUBLIC),
    /** An admin, a role manager, or the owner (self-service) changed the roles. */
    ROLES_CHANGED(HistoryVisibility.PUBLIC),
    /** A login or an API key check took the roles of the identity provider. */
    ROLES_SYNCHRONIZED(HistoryVisibility.PUBLIC),
    /** An admin or a manager reloaded the roles from the identity provider. */
    ROLES_RELOADED(HistoryVisibility.PUBLIC),
    /** The owner resigned a role. */
    ROLE_RESIGNED(HistoryVisibility.PUBLIC),
    /** An admin locked the profile. */
    LOCKED(HistoryVisibility.PRIVATE),
    /** An admin unlocked the profile. */
    UNLOCKED(HistoryVisibility.PRIVATE),
    /** The account was closed. */
    CLOSED(HistoryVisibility.PRIVATE),
    /** The closed account was opened again. */
    RESTORED(HistoryVisibility.PRIVATE),
    /** The retention hold was set. */
    RETENTION_HOLD_SET(HistoryVisibility.PRIVATE),
    /** The retention hold was released. */
    RETENTION_HOLD_RELEASED(HistoryVisibility.PRIVATE),
    /** The owner stored a DriveThruRPG API key. */
    DRIVETHRU_KEY_SET(HistoryVisibility.PRIVATE),
    /** The owner removed the DriveThruRPG API key. */
    DRIVETHRU_KEY_REMOVED(HistoryVisibility.PRIVATE),
    /** The owner linked a Discord account. */
    DISCORD_LINKED(HistoryVisibility.PRIVATE),
    /** The owner or an admin removed the Discord link. */
    DISCORD_UNLINKED(HistoryVisibility.PRIVATE),
    /** The owner created an API key. */
    API_KEY_CREATED(HistoryVisibility.PRIVATE),
    /** An API key was changed. */
    API_KEY_CHANGED(HistoryVisibility.PRIVATE),
    /** An API key was revoked. */
    API_KEY_REVOKED(HistoryVisibility.PRIVATE),
    /** A free text: a manual entry of a user, or an entry migrated from the history of an application (ADR-053). */
    NOTE(HistoryVisibility.PRIVATE);

    private final HistoryVisibility defaultVisibility;

    ProfileHistoryType(final HistoryVisibility defaultVisibility) {
        this.defaultVisibility = defaultVisibility;
    }

    /**
     * @return the visibility of the events of this type that the system writes.
     */
    public HistoryVisibility defaultVisibility() {
        return defaultVisibility;
    }
}
