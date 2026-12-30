/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.api;

/**
 * SPI of an application for an access rule that roles cannot express (ADR-070), for example the editorial sign-in of
 * the Torg Codex. A tool names it in {@link McpAccess#policies()}; the application does not start if no bean has the
 * name.
 */
public interface McpCallerPolicy {
    /**
     * @return the name of the policy in {@link McpAccess#policies()}.
     */
    String name();

    /**
     * @param caller the caller of the tool.
     * @return whether the caller may call the tool.
     */
    boolean permits(McpCaller caller);
}
