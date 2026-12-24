/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.model;

import de.paladinsinn.torg.dcis.domain.model.UserRole;
import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * JPA entity of an API key of a user profile (ADR-061); mapped to the domain model by the persistence adapter. The
 * table holds no secret: only the digest of the whole key, the id of the server key of the digest, and the non-secret
 * prefix. The roles of the key are a small set and loaded with the key. A key is deleted, never
 * deactivated, so the entity has no {@code deleted} column and does not extend {@link DcisEntity}. Equality uses the
 * id only.
 */
@Entity
@Table(
        name = "dcis_api_key",
        uniqueConstraints = @UniqueConstraint(name = "dcis_api_key_secret_hash_uk", columnNames = "secret_hash")
)
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ToString(onlyExplicitlyIncluded = true)
public class ApiKey {
    @Id
    @Column(name = "id", nullable = false, updatable = false)
    @EqualsAndHashCode.Include
    @ToString.Include
    private UUID id;

    @Version
    @Column(name = "version", nullable = false)
    private Integer version;

    @Column(name = "created", nullable = false, updatable = false)
    private OffsetDateTime created;

    @Column(name = "modified")
    private OffsetDateTime modified;

    /** The user profile whose permissions the key carries. */
    @Column(name = "owner_profile_id", nullable = false, updatable = false)
    @ToString.Include
    private UUID ownerProfileId;

    /** The non-secret prefix {@code dcis_<id>}. */
    @Column(name = "prefix", length = 13, nullable = false, updatable = false)
    @ToString.Include
    private String prefix;

    /** The digest of the whole key; never shown in {@link #toString()}. */
    @Column(name = "secret_hash", length = 64, nullable = false, updatable = false)
    private String secretHash;

    /** The id of the server key of the digest; {@code null} for a plain SHA-256 hash of the first version. */
    @Column(name = "digest_key_id", length = 32, updatable = false)
    private String digestKeyId;

    @Column(name = "description", length = 200, nullable = false)
    private String description;

    @Column(name = "expires")
    private OffsetDateTime expires;

    @Column(name = "last_used")
    private OffsetDateTime lastUsed;

    /** The roles of the key; a request uses only those that the owner still holds. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "dcis_api_key_role", joinColumns = @JoinColumn(name = "api_key_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "role", length = 16, nullable = false)
    @ToString.Include
    private Set<UserRole> roles = new HashSet<>();

    /** The most requests per minute; {@code -1} for no limit. */
    @Column(name = "rate_limit", nullable = false)
    @ToString.Include
    private int rateLimit = -1;

    /** Sets the id and the creation time if they are missing, and the time of the change. */
    @PrePersist
    protected void prePersist() {
        OffsetDateTime now = OffsetDateTime.now(Clock.systemUTC());
        if (id == null) {
            id = UUID.randomUUID();
        }
        if (created == null) {
            created = now;
        }
        modified = now;
    }

    /** Sets the time of the change. */
    @PreUpdate
    protected void preUpdate() {
        modified = OffsetDateTime.now(Clock.systemUTC());
    }
}
