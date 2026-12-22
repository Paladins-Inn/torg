/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * The self-service of the roles on the own profile (ADR-056): the check boxes of {@code HANDLER} and
 * {@code COMMANDER}, and a resignation for each held role {@code JUDGE} and {@code ORGA}.
 *
 * @param action      the target of the self-service form.
 * @param roles       the check boxes of the self-service roles, the held ones checked.
 * @param resignation the held roles that the owner may resign; empty if there is none.
 */
public record OwnRolesView(String action, List<Option> roles, List<Resignation> resignation) {
    /**
     * One resignation with its confirmation modal.
     *
     * @param role    the name of the role, for example {@code JUDGE}.
     * @param label   the translated name of the role.
     * @param action  the target of the confirmation, with role and version as query parameters.
     * @param modalId the id of the confirmation modal.
     */
    public record Resignation(String role, String label, String action, String modalId) {
    }
}
