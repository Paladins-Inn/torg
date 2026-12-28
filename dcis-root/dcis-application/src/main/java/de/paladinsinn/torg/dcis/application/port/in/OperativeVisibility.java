/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.Operative;

import java.util.Set;

/**
 * What a caller may see and change of an operative (ADR-041). Each action has a rule of its own: the owner, ORGA, and
 * ADMIN create, edit, and retire operatives; the owner, JUDGE, and ADMIN delete (pseudonymize) and reactivate them;
 * ORGA, JUDGE, and ADMIN assign every operative to another owner. The owner, ORGA, JUDGE, and ADMIN see the owner. The
 * rules decide by the caller only; the state of the operative (retired, pseudonymized) is checked by the use cases,
 * except for the manual history entries of a frozen operative.
 *
 * @author klenkes74
 * @since 1.0.0
 */
public final class OperativeVisibility {
    /** The roles that delete (pseudonymize) and reactivate every operative (ADR-041). */
    public static final Set<String> DELETE_AND_REACTIVATE_ROLES = Set.of("JUDGE", "ADMIN");
    /** The roles that assign every operative to another owner (ADR-041); no player ever takes over an operative. */
    public static final Set<String> ASSIGN_OWNER_ROLES = Set.of("ORGA", "JUDGE", "ADMIN");
    /** The roles that see the owner of every operative, besides the owner (ADR-041). */
    public static final Set<String> SEE_OWNER_ROLES = Set.of("ORGA", "JUDGE", "ADMIN");
    /** The roles that add manual history entries to a frozen (pseudonymized and retired) operative (ADR-041). */
    public static final Set<String> FROZEN_HISTORY_ROLES = Set.of("ADMIN", "JUDGE", "ORGA");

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
        return caller.owns(operative.getOwner()) || hasAny(caller, DELETE_AND_REACTIVATE_ROLES);
    }

    /**
     * Whether the caller assigns the operative to another owner, whatever its state and with or without a present
     * owner.
     *
     * @param operative the operative.
     * @param caller    the caller.
     * @return {@code true} for ORGA, JUDGE, and ADMIN; neither the owner nor another player assigns an owner.
     */
    public static boolean canAssignOwner(final Operative operative, final OperativeCaller caller) {
        return hasAny(caller, ASSIGN_OWNER_ROLES);
    }

    /**
     * @param operative the operative.
     * @param caller    the caller.
     * @return {@code true} for the owner, ORGA, JUDGE, and ADMIN.
     */
    public static boolean canSeeOwner(final Operative operative, final OperativeCaller caller) {
        return caller.owns(operative.getOwner()) || hasAny(caller, SEE_OWNER_ROLES);
    }

    /**
     * A frozen (pseudonymized and retired) operative accepts no change but its reactivation; ADMIN, JUDGE, and ORGA may
     * still add manual history entries to it (ADR-041). Which types a caller adds decides the history (ADR-053).
     *
     * @param operative the operative.
     * @param caller    the caller.
     * @return {@code true} if the operative is not frozen, or if the caller is ADMIN, JUDGE, or ORGA.
     */
    public static boolean canAddHistory(final Operative operative, final OperativeCaller caller) {
        return !operative.isFrozen() || hasAny(caller, FROZEN_HISTORY_ROLES);
    }

    /**
     * The consent to the naming in Core Earth News is a decision of the owner about the own data, so it is not public
     * (ADR-041): the users who see the owner see it.
     *
     * @param operative the operative.
     * @param caller    the caller.
     * @return {@code true} for the owner, ORGA, JUDGE, and ADMIN.
     */
    public static boolean canSeeNewsConsent(final Operative operative, final OperativeCaller caller) {
        return canSeeOwner(operative, caller);
    }

    /**
     * @param operative the operative.
     * @param caller    the caller.
     * @return {@code true} for the owner only: nobody consents for the owner, ADMIN included.
     */
    public static boolean canGrantNewsConsent(final Operative operative, final OperativeCaller caller) {
        return caller.owns(operative.getOwner());
    }

    /**
     * @param operative the operative.
     * @param caller    the caller.
     * @return {@code true} for the owner and ADMIN, who acts on request of the owner.
     */
    public static boolean canWithdrawNewsConsent(final Operative operative, final OperativeCaller caller) {
        return caller.owns(operative.getOwner()) || canSeeNewsConsentEvidence(caller);
    }

    /**
     * @param caller the caller.
     * @return {@code true} for ADMIN only: the evidence of a consent holds contact data.
     */
    public static boolean canSeeNewsConsentEvidence(final OperativeCaller caller) {
        return hasAny(caller, Set.of("ADMIN"));
    }

    private static boolean hasAny(final OperativeCaller caller, final Set<String> roles) {
        return caller.roles().stream().anyMatch(roles::contains);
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
