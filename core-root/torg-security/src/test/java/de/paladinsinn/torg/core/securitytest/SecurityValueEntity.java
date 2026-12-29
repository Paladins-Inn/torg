/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.securitytest;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

/** The values that the stand-in application stores for its profiles, for the additional key of the profile list. */
@Entity
@Table(name = "security_value")
public class SecurityValueEntity {
    @Id
    private Long id;
    @Column(name = "owner_id")
    private UUID owner;
    @Column(name = "content")
    private String content;

    /** For JPA. */
    protected SecurityValueEntity() {
    }
}
