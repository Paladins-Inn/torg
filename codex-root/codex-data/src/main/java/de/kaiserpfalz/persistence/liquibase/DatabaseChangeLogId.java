/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package de.kaiserpfalz.persistence.liquibase;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.io.Serializable;

/**
 * Composite primary key for {@link DatabaseChangeLog}.
 *
 * <p>Liquibase's {@code DATABASECHANGELOG} table does not define a surrogate PK;
 * the logical identity of each applied changeset is the triple
 * (id, author, filename).
 */
@Embeddable
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode
@ToString
public class DatabaseChangeLogId implements Serializable {

    /** Changeset id as declared in the Liquibase changelog file. */
    @Column(name = "id", length = 255, nullable = false)
    private String id;

    /** Author as declared in the Liquibase changelog file. */
    @Column(name = "author", length = 255, nullable = false)
    private String author;

    /** Classpath or filesystem path to the changelog file. */
    @Column(name = "filename", length = 255, nullable = false)
    private String filename;
}

