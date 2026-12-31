/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

/**
 * The DTOs of the MCP tools of Core Earth News (ADR-070). CEN has no REST API, so the tools return the view models of
 * the use cases where they fit and these DTOs elsewhere. They carry no version of the optimistic locking (ADR-006); the
 * shown state of an article is no version.
 */
package de.paladinsinn.torg.cen.mcp.dto;
