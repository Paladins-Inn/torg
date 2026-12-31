/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.data.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/**
 * An author of an article (table {@code cen_article_author}, ADR-071).
 */
@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class ArticleAuthorEmbeddable {
    /** The user profile of the editor; {@code null} after the purge of the profile. */
    @Column(name = "profile_id")
    private UUID profileId;

    /** The display name of the profile; it stays after the purge. */
    @Column(name = "name", length = 255, nullable = false)
    private String name;
}
