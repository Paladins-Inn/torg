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
    RETIRED,
    /** The deleted data object was restored: {@code Restored <type>}. */
    RESTORED,
    /** An operative was registered for the briefing: {@code Registered operative <id>}. */
    REGISTERED,
    /** The registration of an operative was confirmed: {@code Confirmed operative <id>}. */
    CONFIRMED,
    /** The registration of an operative was declined: {@code Declined operative <id>}. */
    DECLINED,
    /** The registration of an operative was removed: {@code Unregistered operative <id>}. */
    UNREGISTERED,
    /** The commander added an operative personally, with a confirmed registration: {@code Added operative <id>}. */
    ADDED,
    /** The debrief of an operative of a report was written: {@code Debriefed operative <id>}. */
    DEBRIEFED;

    /**
     * @return the message key of the default text; its argument {@code {0}} is the display name of the object type, and
     *         the argument {@code {1}} of the registrations is the id of the operative.
     */
    public String key() {
        return "history.default." + name().toLowerCase(Locale.ROOT);
    }
}
