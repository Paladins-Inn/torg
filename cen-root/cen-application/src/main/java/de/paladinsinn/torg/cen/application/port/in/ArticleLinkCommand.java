/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.in;

import java.util.List;
import java.util.UUID;

/**
 * Driving port: reads the links to operatives of the articles that were stored before Core Earth News stored these links
 * (ADR-065). Every step is idempotent, so several replicas may run it at the same time.
 */
public interface ArticleLinkCommand {
    /**
     * @return the ids of the articles whose links are not read yet.
     */
    List<UUID> findUnread();

    /**
     * Reads and stores the links of an article. An article that links to an operative without a consent gets the notice
     * {@code SOURCE_CONSENT_ENDED}.
     *
     * @param article the id of the article.
     * @return {@code false} if somebody else has read the links.
     */
    boolean readLinks(UUID article);
}
