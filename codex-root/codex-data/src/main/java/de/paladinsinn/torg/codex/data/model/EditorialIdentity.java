/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "torg_editorial_identity")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class EditorialIdentity {
    @Id
    @GeneratedValue
    @Getter
    private UUID id;
    @Column(name = "issuer", nullable = false, updatable = false)
    private String issuer;
    @Column(name = "subject", nullable = false, updatable = false)
    private String subject;
    @Getter
    @Setter
    @Column(name = "display_name", nullable = false, unique = true)
    private String displayName;
    @Getter
    @Column(name = "closed_at")
    private Instant closedAt;
    @Column(name = "purge_after")
    private Instant purgeAfter;
    @Column(name = "retention_hold", nullable = false)
    private boolean retentionHold;

    /**
     * Creates the local identity of a verified OIDC principal.
     *
     * <p>Explicit constructor: it sets only some columns; Lombok cannot generate a constructor for a subset of JPA fields.
     *
     * @param issuer the verified token issuer
     * @param subject the verified token subject
     * @param displayName the unique name shown for this editor
     */
    public EditorialIdentity(String issuer, String subject, String displayName) {
        this.issuer = issuer;
        this.subject = subject;
        this.displayName = displayName;
    }
}
