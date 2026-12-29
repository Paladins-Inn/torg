/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.model;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.envers.NotAudited;
import org.hibernate.envers.Audited;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * A published Torg Eternity product (book, deck, supplement, etc.) available on DriveThruRPG.
 *
 * <p>Each publication is identified by a stable {@link #codexId} (e.g. {@code "core-rulebook"})
 * and may be sold under several DriveThru product IDs (English original + localised editions).
 * The {@link #primaryProductId} is the canonical English product ID used for cover images.
 */
@Entity
@Audited(withModifiedFlag = true)
@Table(name = "torg_publication")
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
public class Publication {

    private static final String DRIVETHRURPG_COVER_BASE = "https://www.drivethrurpg.com/images/3444/";

    /** Primary key – stable UUID generated from the codex id. */
    @Id
    private UUID id;

    /**
     * Stable human-readable identifier for this publication within the codex
     * (e.g. {@code "core-rulebook"}, {@code "sourcebook-aysle"}).
     */
    @Column(name = "codex_id", length = 128, nullable = false, unique = true)
    private String codexId;

    /** Full title of this publication. */
    @Column(nullable = false)
    private String name;

    /**
     * Editorial aggregate revision, advanced only by the editorial writer's compare-and-advance update.
     */
    @NotAudited
    @Column(name = "editorial_revision", insertable = false, updatable = false)
    @Setter(AccessLevel.NONE)
    private long editorialRevision;

    /**
     * The canonical (English) DriveThruRPG product ID used for cover-image URLs.
     */
    @Column(name = "primary_product_id", nullable = false)
    private int primaryProductId;

    /**
     * Name of the third-party author/publisher, or {@code null} for official Ulisses / Pinnacle
     * products.
     */
    @Column(name = "third_party")
    private String thirdParty;

    /**
     * All known DriveThruRPG product IDs for this publication (English + localised editions).
     */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(
            name = "torg_publication_product_ids",
            joinColumns = @JoinColumn(name = "publication_id"))
    @Column(name = "product_id")
    private Set<Integer> productIds = new HashSet<>();

    /**
     * Returns the DriveThruRPG cover-image URL for this publication, based on the
     * {@link #primaryProductId}.
     *
     * @return full cover URL, e.g.
     *         {@code https://www.drivethrurpg.com/images/3444/216248.jpg}
     */
    public String getCoverURL() {
        return DRIVETHRURPG_COVER_BASE + primaryProductId + ".jpg";
    }
}

