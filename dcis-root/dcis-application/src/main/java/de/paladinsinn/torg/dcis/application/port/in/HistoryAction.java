/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.Locale;

/**
 * The use cases that write a history entry with a default text (ADR-053).
 */
public enum HistoryAction {
    /** The data object was created: {@code Created <type>}. */
    CREATED,
    /** The data object was modified: {@code Modified <type>}. */
    MODIFIED,
    /** The data object was deleted (pseudonymized): {@code Deleted <type>}. */
    DELETED,
    /** The operative was retired, a use case with a default of its own: {@code Retired <type>}. */
    RETIRED;

    /**
     * @return the message key of the default text; its argument {@code {0}} is the display name of the object type.
     */
    public String key() {
        return "history.default." + name().toLowerCase(Locale.ROOT);
    }
}
