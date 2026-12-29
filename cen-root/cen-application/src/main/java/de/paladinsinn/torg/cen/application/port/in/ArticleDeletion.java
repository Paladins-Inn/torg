/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.in;

import java.util.List;
import java.util.UUID;

/**
 * The result of the deletion of articles (ADR-065).
 *
 * @param deleted the ids of the deleted articles.
 * @param skipped the ids of the articles that stay, because they changed since the question, or that the editor may not edit
 *                or that do not exist; the reasons are not told apart.
 * @param images  the images of the deleted articles; no article has them any more.
 */
public record ArticleDeletion(List<UUID> deleted, List<UUID> skipped, List<UUID> images) {
    /**
     * Copies the lists.
     */
    public ArticleDeletion {
        deleted = List.copyOf(deleted);
        skipped = List.copyOf(skipped);
        images = List.copyOf(images);
    }
}
