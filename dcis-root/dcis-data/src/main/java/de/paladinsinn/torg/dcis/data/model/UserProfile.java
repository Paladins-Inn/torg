/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.model;

import de.paladinsinn.torg.dcis.data.crypto.EncryptedStringConverter;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import org.hibernate.annotations.SQLRestriction;

import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * JPA entity of a user profile (ADR-056); mapped to the domain model by the persistence adapter. Equality uses the id
 * only ({@link DcisEntity}). The roles and the blacklist are small sets and loaded with the profile.
 */
@Entity
@Table(
        name = "dcis_user_profile",
        uniqueConstraints = {
            @UniqueConstraint(name = "dcis_user_profile_identity_uk", columnNames = {"issuer", "subject"}),
            @UniqueConstraint(name = "dcis_user_profile_user_name_uk", columnNames = "user_name")
        }
)
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
@ToString(callSuper = true, onlyExplicitlyIncluded = true)
public class UserProfile extends DcisEntity {
    /** The OpenID Connect issuer; with the subject the immutable identity of the user. */
    @Column(name = "issuer", length = 255, nullable = false, updatable = false)
    private String issuer;

    /** The OpenID Connect subject, the user id at the identity provider. */
    @Column(name = "subject", length = 255, nullable = false, updatable = false)
    private String subject;

    /** The {@code preferred_username}: the unique name of the user. */
    @Column(name = "user_name", length = 100, nullable = false)
    private String userName;

    @Column(name = "name", length = 100, nullable = false)
    private String name;

    /** Encrypted (ADR-009): the column holds {@code v1:<key id>:<cipher text>}, never the address. */
    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "email", length = 512)
    private String email;

    /** Encrypted (ADR-009) like the email address. */
    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "discord_id", length = 256)
    private String discordId;

    @Column(name = "publicly_visible", nullable = false)
    @ToString.Include
    private boolean publiclyVisible;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "dcis_user_profile_role", joinColumns = @JoinColumn(name = "user_profile_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "role", length = 16, nullable = false)
    @ToString.Include
    private Set<UserRole> roles = new HashSet<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "dcis_user_profile_blacklist", joinColumns = @JoinColumn(name = "user_profile_id"))
    @Column(name = "blocked_id", nullable = false)
    private Set<UUID> blacklist = new HashSet<>();

    /** The slugs of the factions for which a commander runs missions and notes to operatives (ADR-056). */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "dcis_user_profile_commander_faction", joinColumns = @JoinColumn(name = "user_profile_id"))
    @Column(name = "faction_slug", length = 128, nullable = false)
    private Set<String> commanderFactions = new HashSet<>();

    /** When the roles were last checked at the identity provider for an API key (ADR-061); {@code null} if never. */
    @Column(name = "roles_verified")
    private OffsetDateTime rolesVerified;

    /** The IANA time zone id in which the web UI shows times to the user (ADR-044); UTC by default. */
    @Column(name = "time_zone", length = 64, nullable = false)
    private String timeZone = "UTC";

    /**
     * The history (audit log) of the profile (ADR-053). Read-only and never loaded with the profile: pages read the
     * history in a query of their own, and the history service writes the entries.
     */
    @OneToMany(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id", referencedColumnName = "id", insertable = false, updatable = false)
    @SQLRestriction("owner_type = 'USER_PROFILE'")
    private Set<HistoryEntry> historyEntries = new HashSet<>();
}
