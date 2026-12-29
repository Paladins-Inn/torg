/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.historytest;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import org.hibernate.envers.Audited;

import java.io.Serializable;
import java.util.UUID;

/** A member of an object that is an entity of its own, like the blacklist of a user profile of the DCIS. */
@Entity
@Table(name = "sample_link")
@IdClass(SampleLink.Key.class)
@Audited(withModifiedFlag = true)
public class SampleLink {
    @Id
    @Column(name = "owner_id")
    UUID owner;
    @Id
    @Column(name = "target")
    String target;

    protected SampleLink() {
    }

    SampleLink(final UUID owner, final String target) {
        this.owner = owner;
        this.target = target;
    }

    /** The key. */
    public record Key(UUID owner, String target) implements Serializable {
    }
}
