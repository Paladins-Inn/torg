/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.model;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.envers.Audited;
import org.hibernate.annotations.SQLRestriction;

import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * A faction of the Possibility Wars (ADR-019, ADR-043). The restriction hides a deleted faction from every read, so no
 * query can forget it; only its unique slug stays visible to the database.
 */
@Entity
@Audited(withModifiedFlag = true)
@Table(name = "torg_faction")
@SQLRestriction("deleted IS NULL")
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
public class Faction extends TorgEntity {

    /** The stable slug, set at creation and never changed. */
    @Column(name = "slug", length = 63, nullable = false, unique = true, updatable = false)
    private String slug;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "torg_faction_products", joinColumns = @JoinColumn(name = "faction_id"))
    @Column(name = "product")
    private Set<String> products = new HashSet<>();

    /** The slug of the cosm, set at creation and never changed. */
    @Column(name = "cosm", length = 128, nullable = false, updatable = false)
    private String cosm;

    @Column(name = "system_name", length = 100)
    private String systemName;

    @Column(columnDefinition = "TEXT")
    private String text;

    /** The id of the logo in the shared image function (ADR-042). */
    @Column(name = "logo_image_id")
    private UUID logo;

    /** The id of the favicon in the shared image function (ADR-042). */
    @Column(name = "favicon_image_id")
    private UUID favicon;

    /** The id of the icon in the shared image function (ADR-042). */
    @Column(name = "icon_image_id")
    private UUID icon;

    /** The time of the deletion; {@code null} for a faction that readers and editors find. */
    @Column(name = "deleted")
    private OffsetDateTime deleted;

    /** Returns {@link #text} rendered and product-gate-filtered by the injected censor. */
    public String getText() {
        return render(text);
    }

    /**
     * Returns the raw, un-rendered {@link #text} without applying the censor.
     * Used by the entity&#8596;domain persistence mapper, which must preserve the
     * exact persisted value; product-gate rendering is a presentation concern.
     */
    public String getRawText() {
        return text;
    }
}
