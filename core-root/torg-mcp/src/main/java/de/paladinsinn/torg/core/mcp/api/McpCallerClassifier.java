/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.api;

import java.util.Optional;
import org.springframework.security.core.Authentication;

/**
 * SPI of an application for an authentication that torg-mcp does not know (ADR-070), for example the DriveThruRPG key
 * of the Torg Codex. torg-mcp asks every bean of this type, in their order, before its own rules.
 */
@FunctionalInterface
public interface McpCallerClassifier {
    /**
     * @param authentication the authentication of the request, never anonymous.
     * @return the caller, with a rate key that contains no credential; empty if the authentication is not of the
     *         application.
     */
    Optional<McpCaller> classify(Authentication authentication);
}
