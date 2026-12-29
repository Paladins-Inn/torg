/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.persistence;

import de.paladinsinn.torg.core.security.domain.NotificationChannelPreference;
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
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import org.hibernate.envers.Audited;
import org.hibernate.envers.NotAudited;

import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * JPA entity of a user profile (ADR-064), table {@code torg_user_profile} with its roles
 * ({@code torg_user_profile_role}) and extension attributes ({@code torg_user_profile_attribute}); mapped to the domain
 * model by the persistence adapter. Email, Discord id, and DriveThruRPG API key are encrypted by
 * {@link EncryptedStringConverter} (ADR-009); the adapter encrypts the attributes that the extensions mark as
 * encrypted. The schema comes from the configuration, never from the entity (ADR-047). Equality uses the id only;
 * {@link #toString()} shows no personal data.
 *
 * <p>The change log keeps the former values (ADR-066), but never the identity, contact data, a credential, or an extension
 * attribute, which may be encrypted. The purge of a profile deletes its audit rows.</p>
 */
@Entity
@Audited(withModifiedFlag = true)
@Table(
        name = "torg_user_profile",
        uniqueConstraints = {
            @UniqueConstraint(name = "torg_user_profile_identity_uk", columnNames = {"issuer", "subject"}),
            @UniqueConstraint(name = "torg_user_profile_user_name_uk", columnNames = "user_name"),
            @UniqueConstraint(name = "torg_user_profile_discord_digest_uk", columnNames = "discord_id_digest")
        }
)
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ToString(onlyExplicitlyIncluded = true)
public class TorgUserProfileEntity {
    @Id
    @Column(name = "id", nullable = false, updatable = false)
    @EqualsAndHashCode.Include
    @ToString.Include
    private UUID id;

    @Version
    @Column(name = "version", nullable = false)
    @ToString.Include
    private Long version;

    @NotAudited
    @Column(name = "created", nullable = false, updatable = false)
    private Instant created;

    @NotAudited
    @Column(name = "modified", nullable = false)
    private Instant modified;

    /** The OpenID Connect issuer; with the subject the immutable identity of the user. */
    @NotAudited
    @Column(name = "issuer", length = ColumnLengths.ISSUER, nullable = false, updatable = false)
    private String issuer;

    /** The OpenID Connect subject, the user id at the identity provider. */
    @NotAudited
    @Column(name = "subject", length = ColumnLengths.NAME, nullable = false, updatable = false)
    private String subject;

    @Column(name = "user_name", length = ColumnLengths.NAME, nullable = false)
    private String userName;

    @Column(name = "name", length = ColumnLengths.NAME)
    private String name;

    /** Encrypted (ADR-009). */
    @NotAudited
    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "email", length = ColumnLengths.EMAIL)
    private String email;

    /** Encrypted (ADR-009). */
    @NotAudited
    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "discord_id", length = ColumnLengths.DISCORD_ID)
    private String discordId;

    /** The keyed digest of the Discord id; unique, because the encrypted values differ for the same id. */
    @NotAudited
    @Column(name = "discord_id_digest", length = ColumnLengths.DIGEST)
    private String discordIdDigest;

    /** Encrypted (ADR-009). */
    @NotAudited
    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "drivethru_api_key", length = ColumnLengths.DRIVETHRU_API_KEY)
    private String driveThruRpgApiKey;

    /** The preferred notification channel (ADR-055); {@code null} for the default order. */
    @Enumerated(EnumType.STRING)
    @Column(name = "preferred_notification_channel", length = ColumnLengths.NOTIFICATION_CHANNEL)
    private NotificationChannelPreference preferredNotificationChannel;

    @Column(name = "time_zone", length = ColumnLengths.TIME_ZONE, nullable = false)
    private String timeZone = "UTC";

    @Column(name = "publicly_visible", nullable = false)
    private boolean publiclyVisible;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "torg_user_profile_role", joinColumns = @JoinColumn(name = "user_profile_id"))
    @Column(name = "role", length = ColumnLengths.NAME, nullable = false)
    @ToString.Include
    private Set<String> roles = new HashSet<>();

    @NotAudited
    @Column(name = "roles_verified")
    private Instant rolesVerified;

    @Column(name = "locked")
    @ToString.Include
    private Instant locked;

    @Column(name = "closed_at")
    @ToString.Include
    private Instant closedAt;

    @Column(name = "purge_after")
    private Instant purgeAfter;

    @Column(name = "retention_hold", nullable = false)
    @ToString.Include
    private boolean retentionHold;

    /** The values of the extensions by name; encrypted values hold the stored form of the encryption. */
    @NotAudited
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "torg_user_profile_attribute", joinColumns = @JoinColumn(name = "user_profile_id"))
    @MapKeyColumn(name = "name", length = ColumnLengths.ATTRIBUTE_NAME, nullable = false)
    @Column(name = "value", length = ColumnLengths.ATTRIBUTE_VALUE)
    private Map<String, String> attributes = new HashMap<>();
}
