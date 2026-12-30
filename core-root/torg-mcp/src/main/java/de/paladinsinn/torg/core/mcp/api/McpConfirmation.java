/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.api;

import java.util.Map;
import java.util.Objects;

/**
 * The confirmation of a destructive MCP tool (ADR-070): the argument {@code confirm} MUST repeat the exact value of the
 * argument that identifies the target. The guard checks it for every tool with {@link McpAccess#confirm()}; a tool MAY
 * call it for a target that it resolves itself.
 */
public final class McpConfirmation {
    /** The name of the argument with the confirmation. */
    public static final String ARGUMENT = "confirm";
    /** The violation of a missing or wrong confirmation. */
    public static final String VIOLATION = "confirm";

    private McpConfirmation() {
    }

    /**
     * @param arguments the arguments of the tool call.
     * @param target    the name of the argument that identifies the target.
     * @throws McpToolException with {@link McpErrorCode#INVALID} and the violation {@value #VIOLATION} if the
     *                          confirmation is missing or differs from the target.
     */
    public static void require(final Map<String, Object> arguments, final String target) {
        require(arguments == null ? null : arguments.get(target), arguments == null ? null : arguments.get(ARGUMENT));
    }

    /**
     * @param target       the identifier of the target.
     * @param confirmation the value of the argument {@code confirm}.
     * @throws McpToolException with {@link McpErrorCode#INVALID} and the violation {@value #VIOLATION} if the
     *                          confirmation is missing or differs from the target.
     */
    public static void require(final Object target, final Object confirmation) {
        if (target == null || confirmation == null || target.toString().isBlank()
                || !Objects.equals(target.toString(), confirmation.toString())) {
            throw McpToolException.invalid(VIOLATION);
        }
    }
}
