/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

import java.time.Instant;

/**
 * A new one-time link code (ADR-064): the profile page shows it once.
 *
 * @param code    the code in plain text.
 * @param expires the end of its validity.
 */
public record IssuedLinkCode(String code, Instant expires) {
    @Override
    public String toString() {
        return "IssuedLinkCode[code=REDACTED, expires=" + expires + "]";
    }
}
