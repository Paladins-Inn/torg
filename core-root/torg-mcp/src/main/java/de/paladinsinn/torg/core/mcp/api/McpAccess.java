/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.api;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * The access rule of an MCP tool (ADR-070). Every method with {@code @McpTool} MUST carry it; the application does not
 * start otherwise. The guard of torg-mcp checks the rule before the tool runs, and the list filter hides a tool whose
 * rule the caller does not meet. All conditions apply together. The use cases keep their own checks.
 * <p>
 * The rule MUST match the hints of {@code @McpTool(annotations = @McpAnnotations(...))}: a reading tool sets
 * {@code readOnlyHint = true} and {@code destructiveHint = false}, a writing tool {@code readOnlyHint = false}, a tool
 * with {@link #confirm()} {@code destructiveHint = true}, and {@code openWorldHint} equals {@link #openWorld()}.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface McpAccess {
    /**
     * @return the callers that may call the tool at all.
     */
    McpAudience value() default McpAudience.PUBLIC;

    /**
     * @return the roles of which the caller needs one, without the prefix {@code ROLE_}; empty for no role check.
     */
    String[] roles() default {};

    /**
     * @return the names of the {@link McpCallerPolicy} beans that MUST all permit the caller; empty for none.
     */
    String[] policies() default {};

    /**
     * @return whether the tool changes data. A writing tool needs an active user profile, counts against the rate
     *         limit of the writes, is switched off with {@code torg.mcp.writes.enabled=false}, and is logged.
     */
    boolean write() default false;

    /**
     * @return the name of the argument that identifies the target of a destructive tool; empty for a tool that is not
     *         destructive. The caller MUST repeat its exact value in the argument {@code confirm}.
     */
    String confirm() default "";

    /**
     * @return the group of the tool for the switch {@code torg.mcp.tools.<group>.enabled}; empty for no group.
     */
    String group() default "";

    /**
     * @return whether the tool reaches systems outside the application, for example DriveThruRPG.
     */
    boolean openWorld() default false;
}
