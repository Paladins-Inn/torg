/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.it;

import de.paladinsinn.torg.core.mcp.api.McpAccess;
import de.paladinsinn.torg.core.mcp.api.McpAudience;
import de.paladinsinn.torg.core.mcp.api.McpCaller;
import de.paladinsinn.torg.core.security.application.port.in.ProfileNotFoundException;
import io.modelcontextprotocol.common.McpTransportContext;
import java.util.UUID;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Tools of the test application: one for each kind of rule and failure.
 */
public class SampleTools {
    /**
     * The view of a tool on its caller.
     *
     * @param kind           the kind of the caller in the transport context.
     * @param principal      the name of the authentication in the security context of the thread.
     * @param thread         the name of the thread of the tool.
     * @param contextMatches whether the security context of the thread holds the authentication of the caller.
     */
    public record WhoAmI(String kind, String principal, String thread, boolean contextMatches) {
    }

    /** The failure of the classifier of the test application. */
    public static class SampleMissingException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        /** Creates the failure with a message that MUST NOT reach the caller. */
        public SampleMissingException() {
            super("protected text of the missing sample");
        }
    }

    /**
     * @param context the transport context.
     * @return the view of the tool on its caller.
     */
    @McpTool(name = "whoami", description = "Shows the caller.", generateOutputSchema = true,
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(McpAudience.PUBLIC)
    public WhoAmI whoami(final McpTransportContext context) {
        McpCaller caller = McpCaller.from(context).orElseThrow();
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return new WhoAmI(caller.kind().getTag(), authentication == null ? "" : authentication.getName(),
                Thread.currentThread().getName(), authentication == caller.authentication());
    }

    /**
     * @return a text for administrators.
     */
    @McpTool(name = "secret", description = "Shows a secret.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, roles = "ADMIN")
    public String secret() {
        return "secret";
    }

    /**
     * @return a text for the callers of the test policy.
     */
    @McpTool(name = "policed", description = "Needs the policy.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(policies = "test-policy")
    public String policed() {
        return "policed";
    }

    /**
     * @param id      the target.
     * @param confirm the confirmation.
     * @return the deleted target.
     */
    @McpTool(name = "delete_thing", description = "Deletes a thing.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = true, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, write = true, confirm = "id", group = "things")
    public String deleteThing(@McpToolParam(description = "The thing.") final String id,
                              @McpToolParam(description = "The id of the thing again.", required = false) final String confirm) {
        return "deleted " + id;
    }

    /**
     * @return nothing; the profile is missing.
     */
    @McpTool(name = "fail_missing", description = "Fails like a missing profile.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess
    public String failMissing() {
        throw new ProfileNotFoundException(UUID.randomUUID());
    }

    /**
     * @return nothing; the sample is missing.
     */
    @McpTool(name = "fail_classified", description = "Fails with an exception of the application.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess
    public String failClassified() {
        throw new SampleMissingException();
    }

    /**
     * @return nothing; the tool fails unexpectedly.
     */
    @McpTool(name = "fail_unexpected", description = "Fails unexpectedly.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess
    public String failUnexpected() {
        throw new IllegalStateException("protected text of an unexpected failure");
    }
}
