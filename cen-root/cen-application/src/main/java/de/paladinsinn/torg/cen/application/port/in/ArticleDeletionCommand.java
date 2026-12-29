/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.in;

import de.paladinsinn.torg.cen.domain.EditorCaller;

import java.util.Map;
import java.util.UUID;

/**
 * Driving port of the editors: deletes whole articles in every state, published ones included (ADR-065). No action restores
 * them, and no later event of the source creates a draft again, except for a consent that begins again.
 */
public interface ArticleDeletionCommand {
    /**
     * Deletes articles with their language variants in one transaction. An article whose state or notice is another one than
     * the page of the question showed stays, and so does one of a faction that the editor does not edit. The caller deletes
     * the images of the result after the transaction.
     *
     * @param caller the editor.
     * @param seen   what the page of the question showed about each article, by the id of the article.
     * @return the deleted and the skipped articles.
     */
    ArticleDeletion delete(EditorCaller caller, Map<UUID, SeenArticle> seen);
}
