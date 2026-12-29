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
 * JPA entity of one commander faction of a user profile (ADR-056): a faction (tenant, ADR-043) for which the commander
 * runs missions and notes to operatives. The profile is a shared user profile of torg-security (ADR-064). The pair is
 * the id, so equality uses both.
 */
@Audited(withModifiedFlag = true)
@Entity
@Table(name = "dcis_user_profile_commander_faction")
@IdClass(UserProfileCommanderFaction.Key.class)
@Access(AccessType.FIELD)
@Getter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ToString(onlyExplicitlyIncluded = true)
public class UserProfileCommanderFaction {
    /** The profile of the commander. */
    @Id
    @Column(name = "user_profile_id", nullable = false, updatable = false)
    @EqualsAndHashCode.Include
    @ToString.Include
    private UUID profile;

    /** The slug of the faction. */
    @Id
    @Column(name = "faction_slug", length = 128, nullable = false, updatable = false)
    @EqualsAndHashCode.Include
    @ToString.Include
    private String faction;

    /**
     * The id of a commander faction.
     *
     * @param profile the profile of the commander.
     * @param faction the slug of the faction.
     */
    public record Key(UUID profile, String faction) implements Serializable {
    }
}
