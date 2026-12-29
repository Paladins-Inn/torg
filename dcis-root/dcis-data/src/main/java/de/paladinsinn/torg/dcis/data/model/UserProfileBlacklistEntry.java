/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.model;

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
import lombok.ToString;
import org.hibernate.envers.Audited;

import java.io.Serializable;
import java.util.UUID;

/**
 * JPA entity of one entry of the blacklist of a user profile (ADR-056): the profile does not want to share a gaming
 * session with the blocked profile. Both reference the shared user profiles of torg-security (ADR-064). The pair is the
 * id, so equality uses both.
 */
@Audited(withModifiedFlag = true)
@Entity
@Table(name = "dcis_user_profile_blacklist")
@IdClass(UserProfileBlacklistEntry.Key.class)
@Access(AccessType.FIELD)
@Getter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ToString(onlyExplicitlyIncluded = true)
public class UserProfileBlacklistEntry {
    /** The profile that blocks. */
    @Id
    @Column(name = "user_profile_id", nullable = false, updatable = false)
    @EqualsAndHashCode.Include
    @ToString.Include
    private UUID profile;

    /** The blocked profile. */
    @Id
    @Column(name = "blocked_id", nullable = false, updatable = false)
    @EqualsAndHashCode.Include
    @ToString.Include
    private UUID blocked;

    /**
     * The id of an entry.
     *
     * @param profile the profile that blocks.
     * @param blocked the blocked profile.
     */
    public record Key(UUID profile, UUID blocked) implements Serializable {
    }
}
