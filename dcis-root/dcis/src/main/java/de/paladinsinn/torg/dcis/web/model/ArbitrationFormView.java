/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;
import java.util.Set;

/**
 * The form of an arbitration (ADR-060): the start form names the subject and asks for name and claim; the edit form
 * adds the parties and carries the version as a hidden field.
 *
 * @param frame        the layout data.
 * @param editing      {@code true} for the edit form, {@code false} for the start form.
 * @param id           the id of the arbitration; {@code null} in the start form.
 * @param version      the version the user opened; {@code null} in the start form.
 * @param action       the target of the form.
 * @param cancelUrl    the page that Cancel leads back to.
 * @param historyUrl   the history fragment of the edit form; {@code null} in the start form.
 * @param subject      the translated type of the subject.
 * @param subjectUrl   the page of the subject; {@code null} for none.
 * @param subjectType  the type of the subject, a hidden field of the start form.
 * @param subjectId    the id of the subject, a hidden field of the start form.
 * @param first        one user of a challenged blocklist entry, a hidden field of the start form.
 * @param second       the other user of a challenged blocklist entry, a hidden field of the start form.
 * @param name         the entered name.
 * @param claim        the entered claim.
 * @param historyEntry the entered text of the history entry.
 * @param parties      the parties with the choice of their roles (edit form).
 * @param candidates   the user profiles that may become a new party (edit form).
 * @param roles        the roles of a new party (edit form).
 * @param errors       the translated errors of the form.
 * @param invalid      the names of the fields with an error: {@code name}, {@code claim}, {@code parties}, and
 *                     {@code historyEntry}.
 */
public record ArbitrationFormView(
        Frame frame, boolean editing, String id, Integer version, String action, String cancelUrl, String historyUrl,
        String subject, String subjectUrl, String subjectType, String subjectId, String first, String second,
        String name, String claim, String historyEntry, List<ArbitrationPartyView> parties, List<Option> candidates,
        List<Option> roles, List<String> errors, Set<String> invalid) {
    /**
     * Copies the lists.
     *
     * @param frame        the layout data.
     * @param editing      whether this is the edit form.
     * @param id           the id of the arbitration.
     * @param version      the version.
     * @param action       the target of the form.
     * @param cancelUrl    the page of Cancel.
     * @param historyUrl   the history fragment.
     * @param subject      the translated subject.
     * @param subjectUrl   the page of the subject.
     * @param subjectType  the type of the subject.
     * @param subjectId    the id of the subject.
     * @param first        one user of a blocklist entry.
     * @param second       the other user of a blocklist entry.
     * @param name         the name.
     * @param claim        the claim.
     * @param historyEntry the text of the history entry.
     * @param parties      the parties.
     * @param candidates   the candidates for a new party.
     * @param roles        the roles of a new party.
     * @param errors       the errors.
     * @param invalid      the fields with an error.
     */
    public ArbitrationFormView {
        parties = parties == null ? List.of() : List.copyOf(parties);
        candidates = candidates == null ? List.of() : List.copyOf(candidates);
        roles = roles == null ? List.of() : List.copyOf(roles);
        errors = errors == null ? List.of() : List.copyOf(errors);
        invalid = invalid == null ? Set.of() : Set.copyOf(invalid);
    }

    /**
     * @param field the name of a field.
     * @return {@code true} if the field has an error.
     */
    public boolean isInvalid(final String field) {
        return invalid.contains(field);
    }
}
