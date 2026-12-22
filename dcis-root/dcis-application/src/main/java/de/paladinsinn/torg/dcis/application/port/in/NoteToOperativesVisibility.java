/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;

import java.time.Clock;
import java.util.Collection;

/**
 * Who may see and change notes to operatives (data object page, roles of the DCIS).
 *
 * <ul>
 *     <li>Only {@code ORGA} and {@code ADMIN} create, change, assign, delete, and restore notes.</li>
 *     <li>{@code ORGA}, {@code JUDGE}, and {@code ADMIN} ({@link MissionVisibility#MANAGER_ROLES}) see every note, also
 *     before its publish date, and its internal note.</li>
 *     <li>From its publish date, a note is visible to the handlers of the factions involved: signed-in users with an
 *     active operative of one of the factions of the note. Commanders ({@value BriefingVisibility#COMMANDER_ROLE})
 *     see it too, so that they can answer it with a report.</li>
 *     <li>Nobody else sees a note; it looks exactly like a missing one.</li>
 * </ul>
 *
 * @author klenkes74
 * @since 2.0.1
 */
public final class NoteToOperativesVisibility {
    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private NoteToOperativesVisibility() {
    }

    /**
     * @param caller the caller.
     * @return {@code true} for {@code ORGA} and {@code ADMIN}.
     */
    public static boolean canManage(final OperativeCaller caller) {
        return caller.isPrivileged();
    }

    /**
     * @param caller the caller.
     * @return {@code true} for {@code ORGA}, {@code JUDGE}, and {@code ADMIN}: they see every note and its internal
     *         note.
     */
    public static boolean seesAll(final OperativeCaller caller) {
        return MissionVisibility.canManage(caller);
    }

    /**
     * @param note             the note.
     * @param handledFactions  the factions of the active operatives of the caller.
     * @param caller           the caller.
     * @param clock            the clock to read the current time from.
     * @return {@code true} if the caller may see the note.
     */
    public static boolean canRead(final NoteToOperatives note, final Collection<String> handledFactions,
                                  final OperativeCaller caller, final Clock clock) {
        return seesAll(caller) || (!caller.isAnonymous() && note.isPublished(clock)
                && (caller.roles().contains(BriefingVisibility.COMMANDER_ROLE)
                || handledFactions.stream().anyMatch(note::isAssignedTo)));
    }
}
