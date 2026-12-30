/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.api;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * The stable codes of the failed MCP tool calls (ADR-070). A failed call is a tool result with {@code isError} and the
 * code in its content; the code is also the value of the metric tag {@code outcome}.
 */
@Getter
@RequiredArgsConstructor
public enum McpErrorCode {
    /** The object does not exist, or the caller may not know that it exists. */
    NOT_FOUND("not_found"),
    /** The caller may not call the tool or change the object. */
    DENIED("denied"),
    /** The arguments are invalid; the result names the violations. */
    INVALID("invalid"),
    /** A change at the same moment or a state of the object prevents the change. */
    CONFLICT("conflict"),
    /** The tool is switched off, or a system it needs is not available. */
    UNAVAILABLE("unavailable"),
    /** The caller exceeded the rate limit of the writes. */
    RATE_LIMITED("rate_limited"),
    /** An unexpected failure; the result carries no detail. */
    ERROR("error");

    /** The code in the result and the value of the metric tag {@code outcome}. */
    private final String code;
}
