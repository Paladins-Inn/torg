/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.core.content.image.web.FramedImage;

import java.util.List;

/**
 * The detail page of a decision point with its tabs (ADR-062). Readers who do not read everything see the tabs
 * Details, Missions, and Evaluation only (decisions D5, D6, and F44); the other lists are {@code null} for them.
 *
 * @param frame            the layout data.
 * @param id               the id.
 * @param url              the detail page.
 * @param name             the name.
 * @param shortDescription the short description.
 * @param longTextHtml     the world history as sanitised HTML; {@code null} without a long text.
 * @param image            the image as the browser loads it; {@code null} without an image.
 * @param earliestStart    the localised earliest start.
 * @param target           the localised target time.
 * @param state            the slug of the state.
 * @param stateLabel       the localised state.
 * @param rated            the localised time of the rating; {@code null} while unrated.
 * @param factions         the localised names of the factions, joined.
 * @param deleted          whether the decision point is deleted.
 * @param awards           the XP of the factions in the rating; empty while unrated.
 * @param evaluation       the evaluation.
 * @param activeTab        the tab shown first: {@code details}, {@code missions}, {@code reports}, {@code notes},
 *                         {@code evaluation}, {@code rows}, or {@code operatives}.
 * @param missions         the missions.
 * @param reports          the reports; {@code null} for readers who do not read everything.
 * @param notes            the notes to operatives; {@code null} for readers who do not read everything.
 * @param rows             the rows of the debriefs and reports; {@code null} for those readers.
 * @param operatives       the operatives; {@code null} for those readers.
 * @param canManage        whether the reader may change, delete, restore, and rate (ORGA, ADMIN).
 * @param canRate          whether the rating form is offered: a manager, not deleted, due or rated.
 * @param errors           the localised errors of the last action.
 * @param ced              the Core Earth Date (CED) in the language of the reader, or {@code null} (ADR-062).
 */
public record DecisionPointDetailView(Frame frame, String id, String url, String name, String shortDescription,
                                      String longTextHtml, FramedImage image, String earliestStart, String target,
                                      String state, String stateLabel, String rated, String factions, boolean deleted,
                                      List<AwardRow> awards, EvaluationView evaluation, String activeTab,
                                      LinkListView missions, LinkListView reports, LinkListView notes,
                                      OutcomeListView rows, OutcomeListView operatives, boolean canManage,
                                      boolean canRate, List<String> errors, String ced) {
    /**
     * @return {@code true} if the reader sees the reports, the notes, the rows, and the operatives.
     */
    public boolean readsAll() {
        return rows != null;
    }
}
