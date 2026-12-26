/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

import de.paladinsinn.torg.core.security.domain.Violation;
import lombok.Getter;

import java.util.List;

/** The data of an API key violates the rules. */
@Getter
public class InvalidApiKeyException extends RuntimeException {
    /** The violations. */
    private final transient List<Violation> violations;

    /**
     * @param violations the violations.
     */
    public InvalidApiKeyException(final List<Violation> violations) {
        super("Invalid API key: " + violations);
        this.violations = List.copyOf(violations);
    }
}
