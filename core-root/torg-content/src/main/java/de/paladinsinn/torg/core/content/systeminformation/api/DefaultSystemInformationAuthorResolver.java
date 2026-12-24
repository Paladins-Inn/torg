/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation.api;

import org.springframework.security.core.Authentication;

/** The default author of a REST call: the name of the authentication, for a JWT the claim {@code sub} (ADR-059). */
public class DefaultSystemInformationAuthorResolver implements SystemInformationAuthorResolver {
    @Override
    public String authorName(final Authentication authentication) {
        return authentication.getName();
    }
}
