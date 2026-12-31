/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.mcp.dto;

import de.paladinsinn.torg.cen.application.port.in.EditorArticleView;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceNotice;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * A news article as an editor sees it (ADR-065, ADR-071): its state, its language variants with the AI flag, the switch
 * of the AI label, its authors, its images, the copy of its DCIS object, and the team of a debrief or report. The tools
 * that change an article need its {@code state} and its {@code notice} as they were read here; they are the shown state,
 * not a version (ADR-006).
 *
 * @param id            the id of the article.
 * @param faction       the faction of the article.
 * @param sourceKind    the kind of its DCIS object.
 * @param sourceId      the id of its DCIS object.
 * @param state         the state.
 * @param edited        whether an editor changed it.
 * @param notice        the notice about a change of the DCIS object; {@code null} if none.
 * @param created       the time it was created.
 * @param modified      the time of its last change.
 * @param released      the time of its release; {@code null} if never released.
 * @param withdrawn     the time of its withdrawal; {@code null} if not withdrawn.
 * @param titleImage    the id of the title image; {@code null} if none.
 * @param images        the ids of the images of the article; an image is at {@code /images/<id>}.
 * @param aiLabelHidden whether an editor hid the AI label.
 * @param authors       the names of the authors, in the order of their first change.
 * @param variants      the language variants.
 * @param source        the copy of the DCIS object; {@code null} if it is gone.
 * @param dcisUrl       the address of the DCIS object in the DCIS.
 * @param team          the confirmed team of a debrief or report.
 */
public record EditorArticleMcpDto(UUID id, String faction, SourceKind sourceKind, UUID sourceId, ArticleState state,
                                  boolean edited, SourceNotice notice, Instant created, Instant modified,
                                  Instant released, Instant withdrawn, UUID titleImage, List<UUID> images,
                                  boolean aiLabelHidden, List<String> authors, List<EditorVariantMcpDto> variants,
                                  EditorSourceMcpDto source, String dcisUrl, List<EditorArticleView.TeamEntry> team) {
}
