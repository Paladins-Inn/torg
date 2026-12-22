/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.Violation;

import java.util.List;

/**
 * A data object or the text of its history entry violates the DCIS rules. The base of the exceptions of the single
 * kinds of data objects; it carries the violations as translatable codes and as English messages.
 *
 * @author klenkes74
 * @since 2.0.1
 */
public abstract class InvalidDataException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /** The rule violations as English messages. */
    private final List<String> violations;
    /** The rule violations as translatable codes. */
    private final transient List<Violation> violationCodes;

    /**
     * @param violations the rule violations as codes.
     */
    // Explicit constructor: it computes the message and passes it to super(...), which Lombok cannot express.
    protected InvalidDataException(final List<Violation> violations) {
        this(violations.stream().map(Violation::message).toList(), violations);
    }

    // Explicit constructor: it computes the message and passes it to super(...), which Lombok cannot express.
    private InvalidDataException(final List<String> messages, final List<Violation> codes) {
        super("Data is invalid. errors=" + messages);
        this.violations = List.copyOf(messages);
        this.violationCodes = List.copyOf(codes);
    }

    /**
     * @return the rule violations as translatable codes.
     */
    public List<Violation> violationCodes() {
        return violationCodes;
    }

    /**
     * @return the rule violations as English messages.
     */
    public List<String> getViolations() {
        return violations;
    }
}
