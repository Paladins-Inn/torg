/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.api;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * The kind of the credential of an MCP caller (ADR-070). Its tag is the value of the metric tag {@code caller}.
 */
@Getter
@RequiredArgsConstructor
public enum McpCallerKind {
    /** No credential. */
    ANONYMOUS("anonymous"),
    /** The DriveThruRPG key of a reader of the Torg Codex in the header {@code Authorization: ApiKey}. */
    DRIVETHRU_KEY("drivethru-key"),
    /** A profile API key in the header {@code X-API-Key} (ADR-064). */
    API_KEY("api-key"),
    /** A bearer token of the OpenID Connect provider. */
    OIDC("oidc"),
    /** Any other authentication. */
    OTHER("other");

    /** The value of the metric tag {@code caller}. */
    private final String tag;
}
