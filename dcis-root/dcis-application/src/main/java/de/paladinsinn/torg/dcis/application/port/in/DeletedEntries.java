/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.Set;
import java.util.UUID;

/**
 * The rule for deleted entries (ADR-007, decision 6): lists, details, counts, and histories hide entries with a
 * {@code deleted} timestamp from every caller. A request may ask for them with {@code includeDeleted=true}; only
 * {@code ADMIN}, {@code JUDGE}, and {@code ORGA} get them, every other caller gets 403. Retired operatives are the
 * exception of ADR-041 and stay readable.
 */
public final class DeletedEntries {
    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private DeletedEntries() {
    }

    /** The roles that may ask for deleted entries. */
    public static final Set<String> ROLES = Set.of("ADMIN", "JUDGE", "ORGA");

    /**
     * @param caller the caller.
     * @return {@code true} if the caller may ask for deleted entries; the UI offers the option only then.
     */
    public static boolean mayInclude(final OperativeCaller caller) {
        return caller.roles().stream().anyMatch(ROLES::contains);
    }

    /**
     * The exception of ADR-007 for commanders: a signed-in caller may list the deleted briefings, reports, and debriefs
     * that the caller commands, in a narrow list view; the query restricts the deleted entries to those. The managers
     * get every deleted entry. Reading the details of a deleted entry stays with {@link #require}.
     *
     * @param includeDeleted whether the request asks for deleted entries.
     * @param caller         the caller.
     * @return {@code includeDeleted}, if the caller is signed in.
     * @throws OperativeAccessDeniedException if the request asks for deleted entries and the caller is anonymous.
     */
    public static boolean requireOwnOrManager(final boolean includeDeleted, final OperativeCaller caller) {
        if (includeDeleted && caller.isAnonymous()) {
            throw new OperativeAccessDeniedException(caller.logId(), null);
        }
        return includeDeleted;
    }

    /**
     * @param includeDeleted whether the request asks for deleted entries.
     * @param caller         the caller.
     * @param objectId       the id of the data object whose entries are requested.
     * @return {@code includeDeleted}, if the caller may ask for deleted entries.
     * @throws OperativeAccessDeniedException if the request asks for deleted entries and the caller may not see them.
     */
    public static boolean require(final boolean includeDeleted, final OperativeCaller caller, final UUID objectId) {
        if (includeDeleted && !mayInclude(caller)) {
            throw new OperativeAccessDeniedException(caller.logId(), objectId);
        }
        return includeDeleted;
    }
}
