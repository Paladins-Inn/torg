/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain;

/** Who sees or edits a profile attribute (ADR-064). The admin always sees and edits it. */
public enum AttributeAccess {
    /** Everybody who sees the profile. */
    PUBLIC,
    /** The owner of the profile and the admin. */
    OWNER,
    /** The admin only. */
    ADMIN
}
