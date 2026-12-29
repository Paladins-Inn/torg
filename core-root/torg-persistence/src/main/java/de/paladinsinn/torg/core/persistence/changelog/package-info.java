/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

/**
 * The overview of the database changes that Liquibase applied: {@code AppliedChangesets} reads the table
 * {@code databasechangelog}, and {@code ChangelogView} with {@code ChangelogTexts} is the model of the shared fragment
 * {@code torg/database/changelog.jte}.
 *
 * <p>This is the only package that reads by JDBC instead of JPA (ADR-004): the table belongs to Liquibase, and an entity
 * would stop an application without the table at its start.
 */
package de.paladinsinn.torg.core.persistence.changelog;
