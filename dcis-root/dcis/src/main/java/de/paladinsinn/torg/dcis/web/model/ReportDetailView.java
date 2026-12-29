/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.core.content.image.web.FramedImage;

import java.util.List;

/**
 * The detail page of a report.
 *
 * @param frame        the layout data.
 * @param id           the id of the report.
 * @param name         the name.
 * @param commander    the commander.
 * @param commanderUrl the page of the commander.
 * @param faction      the translated faction.
 * @param date         the formatted date.
 * @param success      the translated success state.
 * @param successClass the CSS class of the success badge.
 * @param created      the formatted creation time.
 * @param modified     the formatted time of the last change.
 * @param deleted      the formatted deletion time; {@code null} for an active report.
 * @param note         the tile of the note to operatives; {@code null} for none or if the reader may not see it.
 * @param team         the operatives of the team.
 * @param registerable the own operatives the reader may register; empty if none.
 * @param canEdit      whether the reader may change the report.
 * @param activeTab    the tab to show: {@code details} or {@code team}.
 * @param errors       the translated errors of a team action.
 * @param editUrl      the edit page.
 * @param deleteUrl    the target of the delete form.
 * @param restoreUrl   the target of the restore form.
 * @param teamUrl      the base of the team actions.
 * @param historyUrl   the history fragment.
 * @param listUrl      the list page.
 * @param image        the title image as the browser loads it; {@code null} if there is none.
 * @param ced          the Core Earth Date (CED) in the language of the reader, or {@code null} (ADR-062).
 */
public record ReportDetailView(
        Frame frame,
        String id,
        String name,
        String commander,
        String commanderUrl,
        String faction,
        String date,
        String success,
        String successClass,
        String created,
        String modified,
        String deleted,
        NoteTile note,
        List<TeamMemberView> team,
        List<Option> registerable,
        boolean canEdit,
        String activeTab,
        List<String> errors,
        String editUrl,
        String deleteUrl,
        String restoreUrl,
        String teamUrl,
        String historyUrl,
        String listUrl,
        FramedImage image,
        String ced
) {
}
