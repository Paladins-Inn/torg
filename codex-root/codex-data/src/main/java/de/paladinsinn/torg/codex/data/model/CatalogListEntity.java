/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.model;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.FetchType;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.envers.Audited;

import java.util.HashSet;
import java.util.Set;

/**
 * Common base of the list entities: spell list, miracle list, and power list.
 *
 * <p>Each subclass names its collection tables with {@code @AssociationOverride} and owns its ordered list of entries.
 */
@MappedSuperclass
@Audited(withModifiedFlag = true)
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
public abstract class CatalogListEntity extends TorgEntity {

    @ElementCollection(fetch = FetchType.EAGER)
    @Column(name = "product")
    private Set<String> products = new HashSet<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @Column(name = "cosm", length = 128)
    private Set<String> cosms = new HashSet<>();

    /** Slugs of the perks that unlock this list. */
    @ElementCollection(fetch = FetchType.EAGER)
    @Column(name = "perk_slug", length = 128)
    private Set<String> unlockingPerks = new HashSet<>();

    @Column(columnDefinition = "TEXT")
    private String text;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "disable_if", length = 128)
    private String disableIf;

    public String getText() {
        return render(text);
    }

    public String getNotes() {
        return render(notes);
    }

    public String getRawText() {
        return text;
    }

    public String getRawNotes() {
        return notes;
    }
}
