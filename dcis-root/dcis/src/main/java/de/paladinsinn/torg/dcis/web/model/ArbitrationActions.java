/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

/**
 * The actions of the detail page of an arbitration (ADR-060) and their targets. A target is {@code null} if the user
 * may not take the action, so the template shows only what the user may do.
 *
 * @param editUrl        the edit form (preceding judge, admin; active and concluded arbitrations).
 * @param concludeUrl    the target of the judgment form (preceding judge, admin).
 * @param deleteUrl      the target of the deletion (admin).
 * @param restoreUrl     the target of the restoration of a deleted arbitration (preceding judge, admin).
 * @param judgeUrl       the target of the manual assignment of the judge (admin, active arbitration).
 * @param blockUrl       the target that adds a pair to the arbitration-blocklist (judge, admin; no judge who is a
 *                       party).
 * @param unblockUrl     the target that removes a pair from the arbitration-blocklist.
 * @param historyUrl     the history fragment.
 * @param challengeUrl   the form that starts an arbitration about the preceding judge; {@code null} if the user may
 *                       not start one.
 */
public record ArbitrationActions(String editUrl, String concludeUrl, String deleteUrl, String restoreUrl,
                                 String judgeUrl, String blockUrl, String unblockUrl, String historyUrl,
                                 String challengeUrl) {
}
