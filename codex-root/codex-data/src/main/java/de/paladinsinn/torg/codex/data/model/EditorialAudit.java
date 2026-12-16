/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "torg_editorial_audit")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@RequiredArgsConstructor
public class EditorialAudit {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @NonNull @Column(name = "actor_id", updatable = false)
    private UUID actorId;
    @NonNull @Column(name = "target_category", updatable = false)
    private String targetCategory;
    @NonNull @Column(name = "target_id", updatable = false)
    private UUID targetId;
    @NonNull @Column(name = "occurred_at", updatable = false)
    private Instant occurredAt;
    @NonNull @Column(updatable = false)
    private String action;
    @NonNull @Column(name = "resulting_revision", updatable = false)
    private Long resultingRevision;
}
