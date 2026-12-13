/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.List;

/**
 * The operative violates the DCIS rules.
 */
public class InvalidOperativeException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /** The rule violations. */
    private final List<String> violations;

    /**
     * @param violations the rule violations.
     */
    public InvalidOperativeException(final List<String> violations) {
        super("Data is invalid. errors=" + violations);
        this.violations = List.copyOf(violations);
    }

    /**
     * @return the rule violations.
     */
    public List<String> getViolations() {
        return violations;
    }
}
