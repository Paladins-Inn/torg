/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

/**
 * A filter of a list page names a value that the reader may not use, for example the id of a user profile that does
 * not exist or that the reader may not see. The page answers 400.
 */
public class InvalidFilterException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /** The name of the rejected filter parameter. */
    private final String parameter;

    /**
     * @param parameter the name of the rejected filter parameter.
     */
    // Explicit constructor: it computes the message and passes it to super(...), which Lombok cannot express.
    public InvalidFilterException(final String parameter) {
        super("Filter rejected. parameter=" + parameter);
        this.parameter = parameter;
    }

    /**
     * @return the name of the rejected filter parameter.
     */
    public String parameter() {
        return parameter;
    }
}
