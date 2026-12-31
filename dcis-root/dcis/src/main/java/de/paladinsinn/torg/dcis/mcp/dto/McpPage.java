/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp.dto;

import java.util.List;

/**
 * A page of a list of the MCP tools.
 *
 * @param content       the entries of the page.
 * @param page          the zero-based page.
 * @param size          the page size.
 * @param totalElements the number of all entries.
 * @param totalPages    the number of all pages.
 * @param <T>           the type of the entries.
 */
public record McpPage<T>(List<T> content, int page, int size, long totalElements, int totalPages) {
}
