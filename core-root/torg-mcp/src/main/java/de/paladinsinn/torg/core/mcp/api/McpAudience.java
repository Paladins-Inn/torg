/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.api;

/**
 * The callers that may call an MCP tool (ADR-070).
 */
public enum McpAudience {
    /** Every caller, anonymous callers included. */
    PUBLIC,
    /** Every caller with a credential: a bearer token, a profile API key, or a key of the application. */
    AUTHENTICATED,
    /** Every caller with an active user profile (ADR-064); a locked or closed profile is refused. */
    PROFILE
}
