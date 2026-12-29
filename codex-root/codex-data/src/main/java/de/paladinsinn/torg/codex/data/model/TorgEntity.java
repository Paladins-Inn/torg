/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.model;

import de.paladinsinn.torg.codex.domain.markup.Censor;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.envers.NotAudited;
import org.hibernate.envers.Audited;

import java.util.UUID;

/**
 * Common base for all Torg Eternity codex entities.
 *
 * <p>The {@code id} is a UUID generated at persistence time.
 * Each concrete entity class owns its own {@code products} collection to
 * allow proper JPA collection-table naming.
 */
@MappedSuperclass
@Audited(withModifiedFlag = true)
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
public abstract class TorgEntity {

    /** Primary key – auto-generated UUID. */
    @Id
    @GeneratedValue
    private UUID id;

    /** Human-readable name of the entity. */
    private String name;

    /**
     * Editorial aggregate revision. It is only advanced by the editorial writer's compare-and-advance update
     * and never written by entity updates, so other writers cannot move it backwards.
     */
    @NotAudited
    @Column(name = "editorial_revision", insertable = false, updatable = false)
    @Setter(AccessLevel.NONE)
    private long editorialRevision;

    /**
     * Persisted base of the stable reader slug. {@code null} derives the slug from the name; the editorial writer
     * pins the legacy base on the first rename and reserves a collision-free seed on creation.
     */
    @Column(name = "slug_seed")
    private String slugSeed;

    /**
     * Access clearance level for product-gating.
     * {@code null} means publicly accessible.
     * Stored as the Greek symbol (e.g. {@code "α"}) via {@link ClearanceLevelConverter}.
     */
    @Column(name = "clearance_level", length = 4)
    private ClearanceLevel clearanceLevel;

    /**
     * The {@link Censor} to use when rendering product-gated text fields.
     * Set via {@link #withCensor(Censor)} before accessing any rendered text getter.
     */
    @Transient
    private Censor censor;

    /**
     * Associates a {@link Censor} with this entity so that censored text getters
     * (e.g. {@code getText()}, {@code getWorldLaws()}) can be called without
     * passing the censor explicitly on every call.
     *
     * @param censor the censor to use for rendering; must not be {@code null}
     * @return this entity (fluent API)
     */
    @SuppressWarnings("unchecked")
    public <T extends TorgEntity> T withCensor(Censor censor) {
        this.censor = censor;
        return (T) this;
    }

    /**
     * Renders {@code rawText} using the {@link Censor} set by {@link #withCensor}.
     *
     * @throws IllegalStateException if no {@code Censor} has been set
     */
    protected String render(String rawText) {
        if (censor == null) {
            throw new IllegalStateException(
                    "No Censor set on " + getClass().getSimpleName()
                    + ". Call withCensor(Censor) before accessing rendered text fields.");
        }
        return censor.apply(rawText);
    }
}
