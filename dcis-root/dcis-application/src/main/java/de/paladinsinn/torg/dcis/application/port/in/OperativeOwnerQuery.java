/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.UserProfile;

import java.util.List;

/**
 * Driving port: the user profiles that may own an operative (ADR-041).
 */
@FunctionalInterface
public interface OperativeOwnerQuery {
    /**
     * Lists the active user profiles with the role HANDLER, publicly visible or not: whoever assigns an operative has
     * to find every handler. The caller shows only the name and the user name of a profile (ADR-056).
     *
     * @param caller the caller; must be ORGA, JUDGE, or ADMIN.
     * @return all these profiles, ordered by name.
     * @throws OperativeAccessDeniedException if the caller may not assign owners.
     */
    List<UserProfile> candidates(OperativeCaller caller);
}
