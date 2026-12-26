/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.persistence;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.time.Instant;
import java.util.UUID;

/**
 * JPA entity of a one-time link code (ADR-064), table {@code torg_user_profile_link_code}: only the keyed digest of the
 * code, never the code. Equality uses the digest only, and {@link #toString()} does not show it.
 */
@Entity
@Table(name = "torg_user_profile_link_code")
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ToString(onlyExplicitlyIncluded = true)
public class TorgLinkCodeEntity {
    @Id
    @Column(name = "code_digest", length = ColumnLengths.DIGEST, nullable = false, updatable = false)
    @EqualsAndHashCode.Include
    private String codeDigest;

    @Column(name = "user_profile_id", nullable = false, updatable = false)
    @ToString.Include
    private UUID profileId;

    @Column(name = "purpose", length = ColumnLengths.SHORT, nullable = false, updatable = false)
    @ToString.Include
    private String purpose;

    @Column(name = "expires", nullable = false, updatable = false)
    @ToString.Include
    private Instant expires;
}
