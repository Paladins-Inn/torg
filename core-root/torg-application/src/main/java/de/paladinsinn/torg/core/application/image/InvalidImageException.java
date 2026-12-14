/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.image;

import java.util.List;

/** The uploaded data is not an acceptable image. */
public class InvalidImageException extends RuntimeException {
    private final transient List<String> violations;

    public InvalidImageException(List<String> violations) {
        super("Invalid image: " + String.join(" ", violations));
        this.violations = List.copyOf(violations);
    }

    public List<String> violations() {
        return violations;
    }
}
