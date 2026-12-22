/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.Operative;

/**
 * What a caller may see and change of an operative.
 *
 * @author klenkes74
 * @since 1.0.0
 */
public final class OperativeVisibility {
    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private OperativeVisibility() {
    }

    /**
     * @param operative the operative.
     * @param caller    the caller.
     * @return {@code true} for the owner and privileged callers.
     */
    public static boolean canEdit(final Operative operative, final OperativeCaller caller) {
        return caller.isPrivileged() || caller.owns(operative.getOwner());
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
