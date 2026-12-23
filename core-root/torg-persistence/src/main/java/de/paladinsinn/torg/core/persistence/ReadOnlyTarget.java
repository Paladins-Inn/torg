/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence;

/**
 * The CloudNativePG service that the read-only pool connects to (ADR-049). The service names follow the convention
 * {@code <cluster>-rw}, {@code <cluster>-r}, and {@code <cluster>-ro}.
 */
public enum ReadOnlyTarget {
    /** The service {@code -r}: any instance, so the primary serves the reads when no replica is available. */
    ANY("-r"),
    /** The service {@code -ro}: the replicas only; read-only transactions fail without a replica. */
    REPLICA("-ro");

    private final String suffix;

    ReadOnlyTarget(final String suffix) {
        this.suffix = suffix;
    }

    /**
     * @return the suffix that replaces {@code -rw} in the host name.
     */
    public String suffix() {
        return suffix;
    }
}
