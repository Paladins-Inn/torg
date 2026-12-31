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
    DEBRIEFED,
    /** The judgment of an arbitration was recorded (ADR-053, ADR-060): {@code Concluded <type>}. */
    CONCLUDED,
    /** A judge became the preceding judge of an arbitration (ADR-060): {@code Assigned preceding judge <id>}. */
    JUDGE_ASSIGNED,
    /** The preceding judge lost the role {@code JUDGE} (ADR-060): {@code Removed preceding judge <id>}. */
    JUDGE_REMOVED,
    /**
     * The preceding judge became barred by a conflict with the parties (ADR-060): {@code Removed preceding judge <id>
     * because of a conflict of interest}.
     */
    JUDGE_BARRED,
    /** The automatic assignment found no free judge (ADR-060): {@code No judge could be assigned to the <type>}. */
    JUDGE_MISSING,
    /** A user pair was added to the arbitration-blocklist (ADR-060): {@code Added user pair <id> and <id> ...}. */
    BLOCK_ADDED,
    /** A user pair was removed from the arbitration-blocklist (ADR-060): {@code Removed user pair <id> ...}. */
    BLOCK_REMOVED,
    /**
     * A party put the preceding judge of the arbitration on the blacklist of its user profile (ADR-060): {@code The party
     * <id> put the preceding judge <id> on their own blacklist; the assignment stays}.
     */
    BLACKLISTED,
    /**
     * An operative without owner got a new owner (ADR-041): {@code Assigned operative to a new owner}. The entry does
     * not name the owner.
     */
    OWNER_ASSIGNED,
    /**
     * The commander, a judge, or an admin blocked a handler from the briefing (ADR-056): {@code Blocked handler <id>
     * from the briefing}. The entry is {@code private}.
     */
    HANDLER_BLOCKED,
    /** The block of a handler from the briefing was lifted (ADR-056): {@code Unblocked handler <id> from the briefing}. */
    HANDLER_UNBLOCKED;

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
