/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.cen.web.CenFrame;

/**
 * The model of the page {@code cen/pages/editorGone.jte} (ADR-065): the article of a sent form does not exist any more,
 * or the editor may not edit it. The page gives the sent text back.
 *
 * @param frame       the page frame.
 * @param workListUrl the work list.
 * @param form        the sent form.
 */
public record GonePage(CenFrame frame, String workListUrl, ArticleForm form) {
}
