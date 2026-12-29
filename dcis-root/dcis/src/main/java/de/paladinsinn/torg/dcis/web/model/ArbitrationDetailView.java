/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.dcis.application.port.in.ArbitrationShown;

import java.util.List;

/**
 * The detail page of an arbitration (ADR-060). Every action that the user may not take is missing from the model, so
 * the template cannot offer it by mistake; the use cases check every action again.
 *
 * @param frame          the layout data.
 * @param id             the id of the arbitration.
 * @param shown         the claim, the parties, and the judgment of the page, sent back hidden with a judgment.
 * @param shownJudge    the user profile of the preceding judge, sent back hidden with an assignment; {@code null} for none.
 * @param name           the name of the arbitration.
 * @param status         the translated status: active, concluded, or deleted.
 * @param statusCss      the CSS class of the badge of the status.
 * @param subject        the translated subject, for example "Debrief".
 * @param subjectUrl     the page of the subject; {@code null} for none.
 * @param startedBy      the name of the user who started the arbitration, or the translated text for a deactivated
 *                       profile.
 * @param created        the creation time in the time zone of the user.
 * @param modified       the time of the last change in the time zone of the user.
 * @param deleted        the time of the deletion in the time zone of the user; {@code null} if not deleted.
 * @param claim          the statement of claim.
 * @param judgment       the judgment; {@code null} while the arbitration is active.
 * @param judge          the name of the preceding judge, or the translated text for no or an unknown judge.
 * @param parties        the parties.
 * @param blocklist      the entries of the arbitration-blocklist.
 * @param actions        the actions that the user may take and their targets.
 * @param judgeOptions   the judges an admin may choose; empty for every other user.
 * @param partyOptions   the parties that may form a pair of the blocklist; empty if the user may not change it.
 * @param judgmentInput  the judgment to show again in the form after a rejected change.
 * @param judgmentInvalid whether the judgment form was rejected, so the field carries {@code aria-invalid}.
 * @param errors         the translated errors of a rejected change.
 */
public record ArbitrationDetailView(
        Frame frame, String id, ArbitrationShown shown, String shownJudge, String name, String status, String statusCss, String subject,
        String subjectUrl, String startedBy, String created, String modified, String deleted, String claim,
        String judgment, String judge, List<ArbitrationPartyView> parties, List<ArbitrationBlockView> blocklist,
        ArbitrationActions actions, List<Option> judgeOptions, List<Option> partyOptions, String judgmentInput,
        boolean judgmentInvalid, List<String> errors) {
    /**
     * Copies the lists.
     *
     * @param frame         the layout data.
     * @param id            the id of the arbitration.
     * @param name          the name.
     * @param status        the translated status.
     * @param statusCss     the CSS class of the status.
     * @param subject       the translated subject.
     * @param subjectUrl    the page of the subject.
     * @param startedBy     the user who started the arbitration.
     * @param created       the creation time.
     * @param modified      the time of the last change.
     * @param deleted       the time of the deletion.
     * @param claim         the claim.
     * @param judgment      the judgment.
     * @param judge         the preceding judge.
     * @param parties       the parties.
     * @param blocklist     the arbitration-blocklist.
     * @param actions       the actions of the user.
     * @param judgeOptions  the judges an admin may choose.
     * @param partyOptions  the parties for a pair of the blocklist.
     * @param judgmentInput the judgment to show again.
     * @param judgmentInvalid whether the judgment form was rejected.
     * @param errors        the errors.
     */
    public ArbitrationDetailView {
        parties = List.copyOf(parties);
        blocklist = List.copyOf(blocklist);
        judgeOptions = List.copyOf(judgeOptions);
        partyOptions = List.copyOf(partyOptions);
        errors = errors == null ? List.of() : List.copyOf(errors);
    }

    /**
     * @return {@code true} if the arbitration is deleted.
     */
    public boolean isDeleted() {
        return deleted != null;
    }

    /**
     * @return {@code true} if the arbitration has a judgment.
     */
    public boolean isConcluded() {
        return judgment != null;
    }
}
