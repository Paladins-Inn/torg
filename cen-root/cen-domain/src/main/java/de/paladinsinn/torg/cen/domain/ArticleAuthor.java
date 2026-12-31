/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * An author of an article: an editor who saved a change of it (ADR-071). The name is part of the published work and stays
 * with the article for good, also after the purge of the user profile; only the reference to the profile goes then.
 *
 * @param profileId the id of the user profile of the editor; {@code null} after the purge of the profile.
 * @param name      the display name of the profile.
 */
public record ArticleAuthor(UUID profileId, String name) {
    /** The longest name (column {@code name}). */
    public static final int MAX_NAME = 255;

    /**
     * Checks the name and cuts it to the column.
     *
     * @param profileId the id of the user profile, or {@code null}.
     * @param name      the display name.
     * @throws IllegalArgumentException if the name is blank.
     */
    public ArticleAuthor {
        Objects.requireNonNull(name, "name");
        name = name.strip();
        if (name.isEmpty()) {
            throw new IllegalArgumentException("An author needs a name");
        }
        if (name.length() > MAX_NAME) {
            name = name.substring(0, MAX_NAME);
        }
    }
}
