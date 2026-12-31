/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

/**
 * The MCP server of Core Earth News (ADR-065, ADR-070): the security filter chain of {@code /mcp} and {@code /mcp/sso}
 * and the thin tools over the driving ports. Each tool carries the access rule {@code @McpAccess} of torg-mcp, which
 * copies the rules of the pages: the news for everyone, the editor area for the editors of a faction, and the admin
 * pages for the administrators. The use cases keep their own checks, for example the scope of an editor. The profile
 * API keys of CEN are valid only here; CEN still has no REST API.
 */
package de.paladinsinn.torg.cen.mcp;
