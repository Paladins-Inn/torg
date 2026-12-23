/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.List;

/**
 * Settings of the transactions of the use cases (ADR-049). An application names the packages of its use-case classes;
 * the module then runs each public method that a driving port declares in one transaction.
 *
 * @param servicePackages the packages of the use-case classes, including their sub-packages; empty switches the
 *                        transactions of the use cases off.
 * @param readOnlySuffixes a method that only ports with one of these name suffixes declare runs in a read-only
 *                        transaction.
 * @param readWriteSuffixes a method that a port with one of these name suffixes declares runs in a read-write
 *                        transaction, even if a read-only port declares it too.
 */
@ConfigurationProperties(UseCaseTransactionProperties.PREFIX)
public record UseCaseTransactionProperties(
        @DefaultValue List<String> servicePackages,
        @DefaultValue("Query") List<String> readOnlySuffixes,
        @DefaultValue("Command") List<String> readWriteSuffixes) {

    /** Prefix of the configuration properties. */
    public static final String PREFIX = "torg.transactions.use-cases";
}
