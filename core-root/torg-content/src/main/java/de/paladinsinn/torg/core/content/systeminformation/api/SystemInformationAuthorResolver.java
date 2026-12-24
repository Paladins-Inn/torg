/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation.api;

import org.springframework.security.core.Authentication;

/**
 * Names the author of a system information message that a REST call writes (ADR-059). The core does not know the
 * users of an application: an application that keeps user profiles provides its own resolver as a bean and so replaces
 * {@link DefaultSystemInformationAuthorResolver}.
 */
@FunctionalInterface
public interface SystemInformationAuthorResolver {
    /**
     * @param authentication the authenticated user of the REST call; never anonymous.
     * @return the display name that is stored as the author; a blank name stores no author.
     */
    String authorName(Authentication authentication);
}
