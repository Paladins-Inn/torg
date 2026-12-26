/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain;

/** The type of a profile attribute (ADR-064). */
public enum AttributeType {
    /** Free text. */
    STRING,
    /** One of the configured values. */
    ENUM,
    /** A reference to an object of the application, checked by a profile extension. */
    REFERENCE
}
