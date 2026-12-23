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
    /**
     * One side (the owner or the commander) consented to the registration, which still waits for the other side:
     * {@code Approved operative <id>}.
     */
    APPROVED,
    /** The registration of an operative was confirmed: {@code Confirmed operative <id>}. */
    CONFIRMED,
    /** The registration of an operative was declined: {@code Declined operative <id>}. */
    DECLINED,
    /** The registration of an operative was removed: {@code Unregistered operative <id>}. */
    UNREGISTERED,
    /** The commander added an operative personally, with the consent of the commander: {@code Added operative <id>}. */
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

    /**
     * @return the message key of the entry of a registration in the history of the operative, for example
     *         {@code Registered for briefing <id>}; its argument {@code {0}} is the display name of the type of the
     *         briefing or report, and {@code {1}} its id.
     */
    public String operativeKey() {
        return "history.operative." + name().toLowerCase(Locale.ROOT);
    }

    /**
     * @return the message key of the entry of a registration in the history of the user profile of the acting user,
     *         for example {@code Registered operative <id> for briefing <id>}; its argument {@code {0}} is the display
     *         name of the type of the briefing or report, {@code {1}} the id of the operative, and {@code {2}} the id
     *         of the briefing or report.
     */
    public String profileKey() {
        return "history.profile." + name().toLowerCase(Locale.ROOT);
    }
}
