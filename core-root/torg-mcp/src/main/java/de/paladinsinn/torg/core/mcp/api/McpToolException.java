/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.api;

import io.modelcontextprotocol.spec.McpError;
import io.modelcontextprotocol.spec.McpSchema;
import java.io.Serial;
import java.util.List;
import java.util.Objects;
import lombok.Getter;

/**
 * A failed MCP tool call with a stable code (ADR-070). A tool throws it, and the guard of torg-mcp answers with a tool
 * result with {@code isError}, the code, and the violations. Its message is the code only, so it never carries protected
 * text. It extends {@link McpError}, because Spring AI turns every other exception of a tool into a text with the
 * message of the exception; torg-mcp translates the other exceptions of a tool into this one before.
 */
@Getter
public class McpToolException extends McpError {
    @Serial
    private static final long serialVersionUID = 1L;

    /** The code of the failure. */
    private final McpErrorCode code;
    /** The codes of the violations of an invalid call, for example the names of the arguments; never user text. */
    private final transient List<String> violations;

    /**
     * @param code       the code of the failure.
     * @param violations the codes of the violations.
     */
    public McpToolException(final McpErrorCode code, final List<String> violations) {
        super(new McpSchema.JSONRPCResponse.JSONRPCError(McpSchema.ErrorCodes.INTERNAL_ERROR,
                Objects.requireNonNull(code, "code").getCode(), null));
        this.code = code;
        this.violations = List.copyOf(violations);
    }

    /**
     * @param code the code of the failure.
     */
    public McpToolException(final McpErrorCode code) {
        this(code, List.of());
    }

    /**
     * @return the failure for a missing or hidden object.
     */
    public static McpToolException notFound() {
        return new McpToolException(McpErrorCode.NOT_FOUND);
    }

    /**
     * @return the failure for a refused caller.
     */
    public static McpToolException denied() {
        return new McpToolException(McpErrorCode.DENIED);
    }

    /**
     * @param violations the codes of the violations.
     * @return the failure for invalid arguments.
     */
    public static McpToolException invalid(final String... violations) {
        return new McpToolException(McpErrorCode.INVALID, List.of(violations));
    }

    /**
     * @return the failure for a change at the same moment or a state that prevents the change.
     */
    public static McpToolException conflict() {
        return new McpToolException(McpErrorCode.CONFLICT);
    }

    /**
     * @return the failure for a switched-off tool or a system that is not available.
     */
    public static McpToolException unavailable() {
        return new McpToolException(McpErrorCode.UNAVAILABLE);
    }
}
