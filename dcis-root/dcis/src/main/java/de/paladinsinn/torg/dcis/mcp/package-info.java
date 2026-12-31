/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

/**
 * The MCP server of the DCIS (ADR-070): the security filter chain of {@code /mcp} and {@code /mcp/sso} and the thin
 * tools over the driving ports. Each tool carries the access rule {@code @McpAccess} of torg-mcp, which copies the rules
 * of the REST API and of the web UI; the use cases keep their own checks. The tools return the DTOs of the REST API, and
 * the DTOs of the package {@code dto} for the briefings, reports, debriefs, and notes, which have no REST API.
 */
package de.paladinsinn.torg.dcis.mcp;
