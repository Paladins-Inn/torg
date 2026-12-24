/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

/**
 * One arbitration in the list or as a tile (ADR-060): only the data that every reader of the arbitration may see.
 *
 * @param url       the detail page.
 * @param name      the name of the arbitration.
 * @param subject   the translated type of the subject, for example "Debrief".
 * @param status    the translated status: active, concluded, or deleted.
 * @param statusCss the CSS class of the badge of the status.
 * @param judge     the name of the preceding judge, or the translated text for no or an unknown judge.
 * @param created   the creation time in the time zone of the user.
 * @param deleted   whether the arbitration is deleted.
 */
public record ArbitrationRow(String url, String name, String subject, String status, String statusCss, String judge,
                             String created, boolean deleted) {
}
