/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import java.util.Optional;

/**
 * The time zone of the browser of the current login request (ADR-044), which a login gives a new profile. An
 * application provides it as a bean, for example from the cookie of {@code torg-i18n}; without it, a new profile gets
 * UTC.
 */
@FunctionalInterface
public interface LoginTimeZoneSource {
    /**
     * @return the IANA time zone id of the browser; empty if the browser sent none.
     */
    Optional<String> current();
}
