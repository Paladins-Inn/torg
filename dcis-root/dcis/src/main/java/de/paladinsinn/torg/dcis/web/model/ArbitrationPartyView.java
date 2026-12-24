/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * One party of an arbitration (ADR-060) on the detail page and in the edit form.
 *
 * @param profile the id of the user profile of the party.
 * @param name    the name of the party, or the translated text for a deactivated profile.
 * @param role    the translated role of the party in the arbitration.
 * @param roles   the choice of the role in the edit form, with the stored role selected and an entry that removes
 *                the party; empty on the detail page.
 */
public record ArbitrationPartyView(String profile, String name, String role, List<Option> roles) {
    /**
     * Copies the roles.
     *
     * @param profile the id of the user profile of the party.
     * @param name    the name of the party.
     * @param role    the translated role.
     * @param roles   the choice of the role in the edit form.
     */
    public ArbitrationPartyView {
        roles = roles == null ? List.of() : List.copyOf(roles);
    }
}
