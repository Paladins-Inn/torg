/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package de.kaiserpfalz.persistence.liquibase;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

/**
 * Spring Data repository for querying Liquibase's {@code DATABASECHANGELOG} table.
 *
 * <p>This repository is <em>read-only</em> by convention – the table is managed
 * exclusively by Liquibase and must never be modified via JPA.
 */
public interface DatabaseChangeLogRepository
        extends JpaRepository<DatabaseChangeLog, DatabaseChangeLogId> {

    /**
     * Returns all changesets applied by a specific author, ordered by execution sequence.
     */
    List<DatabaseChangeLog> findByChangeLogIdAuthorOrderByOrderExecuted(String author);

    /**
     * Returns all changesets with the given changeset id, regardless of author or file.
     */
    @Query("SELECT c FROM DatabaseChangeLog c WHERE c.changeLogId.id = :changesetId ORDER BY c.orderExecuted")
    List<DatabaseChangeLog> findByChangesetId(String changesetId);

    /**
     * Returns all changesets that were executed successfully.
     */
    List<DatabaseChangeLog> findByExecType(String execType);
}

