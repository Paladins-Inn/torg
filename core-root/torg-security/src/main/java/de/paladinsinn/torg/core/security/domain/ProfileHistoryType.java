/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain;

/**
 * The type of an event in the history of a user profile (ADR-064); stored by name in the column {@code type}, at most 32
 * characters.
 */
public enum ProfileHistoryType {
    /** The first login created the profile. */
    CREATED,
    /** The owner or an admin changed the details. */
    MODIFIED,
    /** A login brought a new user name. */
    USER_NAME_CHANGED,
    /** An admin or a role manager changed the roles. */
    ROLES_CHANGED,
    /** A login or an API key check took the roles of the identity provider. */
    ROLES_SYNCHRONIZED,
    /** An admin reloaded the roles from the identity provider. */
    ROLES_RELOADED,
    /** An admin locked the profile. */
    LOCKED,
    /** An admin unlocked the profile. */
    UNLOCKED,
    /** The account was closed. */
    CLOSED,
    /** An admin opened the closed account again. */
    RESTORED,
    /** The retention hold was set. */
    RETENTION_HOLD_SET,
    /** The retention hold was released. */
    RETENTION_HOLD_RELEASED,
    /** The owner stored a DriveThruRPG API key. */
    DRIVETHRU_KEY_SET,
    /** The owner removed the DriveThruRPG API key. */
    DRIVETHRU_KEY_REMOVED,
    /** The owner linked a Discord account. */
    DISCORD_LINKED,
    /** The owner or an admin removed the Discord link. */
    DISCORD_UNLINKED,
    /** The owner created an API key. */
    API_KEY_CREATED,
    /** An API key was changed. */
    API_KEY_CHANGED,
    /** An API key was revoked. */
    API_KEY_REVOKED
}
