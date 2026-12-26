/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.securitytest;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** An entity of the stand-in application, proving that its own entity scan survives the auto-configuration. */
@Entity
@Table(name = "security_probe")
public class SecurityProbeEntity {
    @Id
    private Long id;

    /** For JPA. */
    protected SecurityProbeEntity() {
    }
}
