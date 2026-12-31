/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.mcp;

import de.paladinsinn.torg.core.mcp.api.McpCaller;
import de.paladinsinn.torg.core.mcp.api.McpCallerPolicy;
import org.springframework.security.core.Authentication;

import java.util.Objects;
import java.util.function.Predicate;

/**
 * An access rule of the MCP tools of Core Earth News that roles alone cannot express (ADR-070): the rule of the editor
 * area or of the admin pages, applied to the authentication of the caller.
 *
 * @param name the name of the policy in {@code @McpAccess(policies = ...)}.
 * @param rule the rule of the pages; it gets {@code null} for an anonymous caller.
 */
public record CenMcpPolicy(String name, Predicate<Authentication> rule) implements McpCallerPolicy {
    /** The policy of the editor area: an editor of at least one faction with an active profile. */
    public static final String EDITOR = "cen-editor";
    /** The policy of the admin pages: an administrator with an active profile. */
    public static final String ADMIN = "cen-admin";

    /**
     * Checks the parts.
     */
    public CenMcpPolicy {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(rule, "rule");
    }

    @Override
    public boolean permits(final McpCaller caller) {
        return rule.test(caller.authentication());
    }
}
