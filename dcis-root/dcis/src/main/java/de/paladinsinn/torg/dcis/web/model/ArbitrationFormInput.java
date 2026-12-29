/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * The submitted fields of the form of an arbitration (ADR-060): the start form names the subject, the edit form the
 * parties.
 *
 * @param shownJudgment the judgment that the arbitration had when the form was opened; blank for none (edit form).
 * @param name         the name of the arbitration.
 * @param claim        the statement of claim.
 * @param historyEntry the text of the history entry; blank for the default text (ADR-053).
 * @param type         the type of the subject (start form): {@code DEBRIEF}, {@code REPORT}, {@code JUDGE}, or
 *                     {@code BLOCKLIST_ENTRY}.
 * @param subject      the id of the subject (start form).
 * @param first        one user of the challenged blocklist entry (start form).
 * @param second       the other user of the challenged blocklist entry (start form).
 * @param party        the ids of the user profiles of the parties (edit form), in the order of {@code partyRole}.
 * @param partyRole    the role of each party (edit form); a blank role removes the party.
 * @param newParty     the id of the user profile of a new party (edit form); blank for none.
 * @param newPartyRole the role of the new party (edit form).
 */
public record ArbitrationFormInput(String shownJudgment, String name, String claim, String historyEntry, String type,
                                   String subject, String first, String second, List<String> party,
                                   List<String> partyRole, String newParty, String newPartyRole) {
    /**
     * @return the ids of the parties; empty if the form sent none.
     */
    public List<String> parties() {
        return party == null ? List.of() : party;
    }

    /**
     * @return the roles of the parties; empty if the form sent none.
     */
    public List<String> partyRoles() {
        return partyRole == null ? List.of() : partyRole;
    }
}
