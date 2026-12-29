/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.historytest;

import jakarta.persistence.Column;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.Version;
import org.hibernate.envers.Audited;

import java.time.Instant;
import java.util.UUID;

/** The common fields of the sample object: only {@code deleted} is audited. */
@MappedSuperclass
public abstract class SampleBase {
    @Id
    UUID id;
    @Version
    Integer version;
    Instant modified;
    @Audited(withModifiedFlag = true)
    @Column(name = "deleted")
    Instant deleted;
}
