/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Settings of the read-only pool (ADR-049). All other connection settings (user, password, schema, pool settings, and
 * the parameters of the JDBC URL) are those of the primary pool.
 *
 * @param enabled         switches the read-only pool on; without it, all transactions use the primary pool.
 * @param target          the service that replaces {@code -rw} in the host name of the primary URL.
 * @param url             a complete JDBC URL that replaces the derived one; blank derives it from the primary URL.
 * @param maximumPoolSize maximum size of the read-only pool; {@code null} takes the value of the primary pool.
 * @param minimumIdle     minimum idle connections of the read-only pool; {@code null} takes the primary value.
 */
@ConfigurationProperties(ReadOnlyDataSourceProperties.PREFIX)
public record ReadOnlyDataSourceProperties(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("any") ReadOnlyTarget target,
        String url,
        Integer maximumPoolSize,
        Integer minimumIdle) {

    /** Prefix of the configuration properties. */
    public static final String PREFIX = "torg.datasource.read-only";
}
