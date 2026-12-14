/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

/**
 * The faction (tenant) is not known.
 */
public class UnknownFactionException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /**
     * @param faction the unknown faction slug.
     */
    public UnknownFactionException(final String faction) {
        super("Unknown faction. faction=" + faction);
    }
}
