/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.Operative;

import java.util.Set;

/**
 * What a caller may see and change of an operative (ADR-041). Each action has a rule of its own: the owner, ORGA, and
 * ADMIN create, edit, and retire operatives; the owner, JUDGE, and ADMIN delete (pseudonymize) and reactivate them.
 * The rules decide by the caller only; the state of the operative (retired, pseudonymized) is checked by the use cases.
 *
 * @author klenkes74
 * @since 1.0.0
 */
public final class OperativeVisibility {
    /** The roles that delete (pseudonymize) and reactivate every operative (ADR-041). */
    public static final Set<String> DELETE_AND_REACTIVATE_ROLES = Set.of("JUDGE", "ADMIN");

    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private OperativeVisibility() {
    }

    /**
     * @param operative the operative.
     * @param caller    the caller.
     * @return {@code true} for the owner and privileged callers (ORGA, ADMIN).
     */
    public static boolean canEdit(final Operative operative, final OperativeCaller caller) {
        return caller.isPrivileged() || caller.owns(operative.getOwner());
    }

    /**
     * @param operative the operative.
     * @param caller    the caller.
     * @return {@code true} for the owner and privileged callers (ORGA, ADMIN), like editing.
     */
    public static boolean canRetire(final Operative operative, final OperativeCaller caller) {
        return canEdit(operative, caller);
    }

    /**
     * @param operative the operative.
     * @param caller    the caller.
     * @return {@code true} for the owner, JUDGE, and ADMIN; ORGA may not delete operatives.
     */
    public static boolean canDelete(final Operative operative, final OperativeCaller caller) {
        return ownerJudgeOrAdmin(operative, caller);
    }

    /**
     * @param operative the operative.
     * @param caller    the caller.
     * @return {@code true} for the owner, JUDGE, and ADMIN; ORGA may not reactivate operatives.
     */
    public static boolean canReactivate(final Operative operative, final OperativeCaller caller) {
        return ownerJudgeOrAdmin(operative, caller);
    }

    private static boolean ownerJudgeOrAdmin(final Operative operative, final OperativeCaller caller) {
        return caller.owns(operative.getOwner())
                || caller.roles().stream().anyMatch(DELETE_AND_REACTIVATE_ROLES::contains);
    }

    /**
     * @param operative the operative.
     * @param caller    the caller.
     * @return {@code true} for the owner and privileged callers.
     */
    public static boolean canSeeOwner(final Operative operative, final OperativeCaller caller) {
        return canEdit(operative, caller);
    }

    /**
     * @param operative the operative.
     * @param caller    the caller.
     * @return {@code true} for privileged callers.
     */
    public static boolean canSeeNotes(final Operative operative, final OperativeCaller caller) {
        return caller.isPrivileged();
    }

    /**
     * @param operative the operative.
     * @param caller    the caller.
     * @return {@code true} for privileged callers.
     */
    public static boolean canEditXpAndNotes(final Operative operative, final OperativeCaller caller) {
        return caller.isPrivileged();
    }
}
