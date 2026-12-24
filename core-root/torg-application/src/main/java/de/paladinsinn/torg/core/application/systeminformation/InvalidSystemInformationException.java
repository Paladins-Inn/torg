/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.systeminformation;

import de.paladinsinn.torg.core.domain.systeminformation.SystemInformationViolation;

import java.util.List;
import java.util.stream.Collectors;

/** The draft of a system information violates the rules (ADR-059). */
public class InvalidSystemInformationException extends RuntimeException {
    private final transient List<SystemInformationViolation> violations;

    public InvalidSystemInformationException(final List<SystemInformationViolation> violations) {
        super("Invalid system information: " + violations.stream().map(SystemInformationViolation::message)
                .collect(Collectors.joining(" ")));
        this.violations = List.copyOf(violations);
    }

    public List<SystemInformationViolation> violations() {
        return violations;
    }
}
