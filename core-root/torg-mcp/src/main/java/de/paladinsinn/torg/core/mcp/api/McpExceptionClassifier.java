/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.api;

import java.util.Optional;

/**
 * SPI of an application for the exceptions of its driving ports (ADR-070). torg-mcp asks every bean of this type, in
 * their order, before its own rules, when a tool fails with an exception that is no {@link McpToolException}. Where the
 * REST API answers a denial like a missing object, the classifier answers {@link McpErrorCode#NOT_FOUND}.
 */
@FunctionalInterface
public interface McpExceptionClassifier {
    /**
     * @param failure the exception of the tool.
     * @return the failure to answer; empty if the exception is not of the application.
     */
    Optional<McpToolException> classify(Throwable failure);
}
