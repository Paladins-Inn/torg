/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.imagetest;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** An entity of the "application", proving that its own entity scan survives the auto-configuration. */
@Entity
@Table(name = "probe")
public class ProbeEntity {
    @Id
    private Long id;

    protected ProbeEntity() {
    }

    public ProbeEntity(Long id) {
        this.id = id;
    }

    public Long getId() {
        return id;
    }
}
