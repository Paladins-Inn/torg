/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.out;

import java.util.List;
import java.util.UUID;

/**
 * Driven port of the authors of the articles (ADR-071): the stored names follow the display name of a profile while it
 * exists, and stay after its purge.
 */
public interface ArticleAuthorPort {
    /**
     * @param profile the id of the user profile.
     * @return the ids of the articles that name the profile as an author.
     */
    List<UUID> articlesOf(UUID profile);

    /**
     * Removes the reference to a purged profile from every author entry; the names stay.
     *
     * @param profile the id of the user profile.
     * @return the number of changed entries.
     */
    int release(UUID profile);
}
