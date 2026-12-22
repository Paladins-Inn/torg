/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.Violation;

import java.util.List;

/**
 * The operative violates the DCIS rules.
 */
public class InvalidOperativeException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /** The rule violations. */
    private final List<String> violations;
    /** The rule violations as translatable codes. */
    private final transient List<Violation> violationCodes;

    /**
     * @param violations the rule violations.
     */
    // Explicit constructor: it computes the message and passes it to super(...), which Lombok cannot express.
    public InvalidOperativeException(final List<String> violations) {
        this(violations, List.of());
    }

    // Explicit constructor: it computes the message and passes it to super(...), which Lombok cannot express.
    private InvalidOperativeException(final List<String> violations, final List<Violation> codes) {
        super("Data is invalid. errors=" + violations);
        this.violations = List.copyOf(violations);
        this.violationCodes = List.copyOf(codes);
    }

    /**
     * @param violations the rule violations as codes.
     * @return the exception carrying the codes and their English messages.
     */
    public static InvalidOperativeException of(final List<Violation> violations) {
        return new InvalidOperativeException(violations.stream().map(Violation::message).toList(), violations);
    }

    /**
     * @return the rule violations as translatable codes (empty if the exception was created from plain texts).
     */
    public List<Violation> violationCodes() {
        return violationCodes;
    }

    /**
     * @return the rule violations.
     */
    public List<String> getViolations() {
        return violations;
    }
}
