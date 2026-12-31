/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.in;

import java.util.UUID;

/**
 * Driving port of the changes of the user profiles that touch the authors of the articles (ADR-071): the name of an author
 * follows the display name of the profile while it exists, and stays after its purge.
 */
public interface ArticleAuthorCommand {
    /**
     * @param profile the id of the renamed user profile.
     * @param name    the new display name; a blank name changes nothing.
     */
    void profileRenamed(UUID profile, String name);

    /**
     * @param profile the id of the user profile before its purge.
     */
    void profilePurged(UUID profile);
}
