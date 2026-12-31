/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.data.model;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.envers.Audited;
import org.hibernate.envers.NotAudited;
import org.hibernate.type.SqlTypes;

/**
 * JPA entity of an article with its language variants and images (ADR-065). Equality uses the id only.
 */
@Entity
@Audited(withModifiedFlag = true)
@Table(name = "cen_article")
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ToString(onlyExplicitlyIncluded = true)
public class ArticleEntity {
    @Id
    @Column(name = "id", nullable = false, updatable = false)
    @EqualsAndHashCode.Include
    @ToString.Include
    private UUID id;

    @Version
    @Column(name = "version", nullable = false)
    private Integer version;

    @Column(name = "faction_slug", length = 128, nullable = false, updatable = false)
    @ToString.Include
    private String faction;

    @Column(name = "source_kind", length = 32, nullable = false, updatable = false)
    private String sourceKind;

    @Column(name = "source_id", nullable = false, updatable = false)
    private UUID sourceId;

    @Column(name = "state", length = 16, nullable = false)
    @ToString.Include
    private String state;

    @NotAudited
    @Column(name = "edited", nullable = false)
    private boolean edited;

    @Column(name = "notice", length = 32)
    private String notice;

    @NotAudited
    @Column(name = "created", nullable = false, updatable = false)
    private Instant created;

    @NotAudited
    @Column(name = "modified", nullable = false)
    private Instant modified;

    @Column(name = "released")
    private Instant released;

    @Column(name = "withdrawn")
    private Instant withdrawn;

    @Column(name = "title_image_id")
    private UUID titleImage;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "cen_article_image", joinColumns = @JoinColumn(name = "article_id"))
    @OrderColumn(name = "position")
    @Column(name = "image_id", nullable = false)
    private List<UUID> images = new ArrayList<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "cen_article_variant", joinColumns = @JoinColumn(name = "article_id"))
    @MapKeyColumn(name = "language", length = 8, nullable = false)
    private Map<String, ArticleVariantEmbeddable> variants = new HashMap<>();

    /** Whether an editor turned the AI label off (ADR-071). */
    @Column(name = "ai_label_hidden", nullable = false)
    private boolean aiLabelHidden;

    /**
     * The authors in the order of their first change (ADR-071). They are not in the change log: they come from it, and their
     * names stay after the purge of a profile.
     */
    @NotAudited
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "cen_article_author", joinColumns = @JoinColumn(name = "article_id"))
    @OrderColumn(name = "position")
    private List<ArticleAuthorEmbeddable> authors = new ArrayList<>();

    /** The ids of the operatives that the variants link to; {@code null} until the application has read them. */
    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "linked_operatives")
    private UUID[] linkedOperatives;
}
