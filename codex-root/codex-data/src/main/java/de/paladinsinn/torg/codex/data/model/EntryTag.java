/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.model;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.UUID;

/**
 * Assignment of a tag to a catalog entry (ADR-035). The entry is identified by its UUID and catalog area, because
 * entries live in one table per category; the tag references {@code torg_tag} and is removed with it.
 */
@Entity
@Table(name = "torg_entry_tag")
@IdClass(EntryTag.Key.class)
@Access(AccessType.FIELD)
@Getter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class EntryTag {

    /** UUID of the tagged entry. */
    @Id
    @EqualsAndHashCode.Include
    @Column(name = "entry_id", nullable = false)
    private UUID entryId;

    /** UUID of the assigned tag. */
    @Id
    @EqualsAndHashCode.Include
    @Column(name = "tag_id", nullable = false)
    private UUID tagId;

    /** Catalog area of the tagged entry, the {@code CatalogArea} constant name. */
    @Column(name = "entry_area", length = 32, nullable = false)
    private String entryArea;

    /**
     * Identity of an assignment.
     */
    @Getter
    @NoArgsConstructor
    @AllArgsConstructor
    @EqualsAndHashCode
    public static class Key implements Serializable {
        private UUID entryId;
        private UUID tagId;
    }
}
