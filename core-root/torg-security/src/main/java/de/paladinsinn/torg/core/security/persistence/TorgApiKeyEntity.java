/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.persistence;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * JPA entity of an API key of a user profile (ADR-061, ADR-064), table {@code torg_api_key} with its roles
 * ({@code torg_api_key_role}). The table holds no secret: only the keyed digest of the whole key, the id of the server
 * key of the digest, and the non-secret prefix. A key is deleted, never deactivated. Equality uses the id only;
 * {@link #toString()} does not show the digest.
 */
@Entity
@Table(
        name = "torg_api_key",
        uniqueConstraints = @UniqueConstraint(name = "torg_api_key_secret_hash_uk", columnNames = "secret_hash")
)
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ToString(onlyExplicitlyIncluded = true)
public class TorgApiKeyEntity {
    @Id
    @Column(name = "id", nullable = false, updatable = false)
    @EqualsAndHashCode.Include
    @ToString.Include
    private UUID id;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "created", nullable = false, updatable = false)
    private Instant created;

    @Column(name = "modified", nullable = false)
    private Instant modified;

    @Column(name = "owner_profile_id", nullable = false, updatable = false)
    @ToString.Include
    private UUID ownerProfileId;

    @Column(name = "prefix", length = ColumnLengths.SHORT, nullable = false, updatable = false)
    @ToString.Include
    private String prefix;

    @Column(name = "secret_hash", length = ColumnLengths.DIGEST, nullable = false, updatable = false)
    private String secretHash;

    @Column(name = "digest_key_id", length = ColumnLengths.SHORT, updatable = false)
    private String digestKeyId;

    @Column(name = "description", length = ColumnLengths.DESCRIPTION)
    private String description;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "torg_api_key_role", joinColumns = @JoinColumn(name = "api_key_id"))
    @Column(name = "role", length = ColumnLengths.NAME, nullable = false)
    @ToString.Include
    private Set<String> roles = new HashSet<>();

    @Column(name = "expires", nullable = false)
    private Instant expires;

    @Column(name = "last_used")
    private Instant lastUsed;

    @Column(name = "rate_limit", nullable = false)
    @ToString.Include
    private int rateLimit = -1;
}
