/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package de.kaiserpfalz.persistence.liquibase;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import org.hibernate.annotations.Immutable;

import java.time.LocalDateTime;

/**
 * Read-only JPA view of Liquibase's internal {@code DATABASECHANGELOGLOCK} table.
 *
 * <p>Liquibase uses this single-row table as a distributed lock during schema
 * migrations.  It must never be written to via JPA.
 */
@Entity
@Table(name = "databasechangeloglock")
@Immutable
@Getter
@Setter
@NoArgsConstructor
@ToString
public class DatabaseChangeLogLock {

    /** Surrogate identifier – Liquibase always inserts a single row with {@code id = 1}. */
    @Id
    @Column(name = "id", nullable = false)
    private Integer id;

    /** {@code true} while a Liquibase migration is running. */
    @Column(name = "locked", nullable = false)
    private boolean locked;

    /** Timestamp when the lock was acquired; {@code null} if not currently locked. */
    @Column(name = "lockgranted")
    private LocalDateTime lockGranted;

    /** Host description of the process that acquired the lock. */
    @Column(name = "lockedby", length = 255)
    private String lockedBy;
}

