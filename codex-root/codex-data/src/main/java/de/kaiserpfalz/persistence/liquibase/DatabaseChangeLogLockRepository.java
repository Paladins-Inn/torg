/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package de.kaiserpfalz.persistence.liquibase;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data repository for Liquibase's {@code DATABASECHANGELOGLOCK} table.
 *
 * <p>Useful for asserting that no migration is stuck or still running.
 */
public interface DatabaseChangeLogLockRepository
        extends JpaRepository<DatabaseChangeLogLock, Integer> {
}

