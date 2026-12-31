/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.mcp;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import de.paladinsinn.torg.codex.application.port.out.EditorialPermissionsPort;
import de.paladinsinn.torg.core.application.systeminformation.InvalidSystemInformationException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationAccessDeniedException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationConflictException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationNotFoundException;
import de.paladinsinn.torg.core.mcp.api.McpExceptionClassifier;
import de.paladinsinn.torg.core.mcp.api.McpToolException;
import de.paladinsinn.torg.core.security.application.port.in.UserNameTakenException;

import java.util.Optional;

/**
 * The failures of the driving ports of the Torg Codex as MCP failures (ADR-070). Like the editorial admin API, a record
 * outside the scope of the editor answers {@code not_found}. A failure carries the codes of its violations, never its
 * message.
 */
public class CodexMcpExceptions implements McpExceptionClassifier {
    @Override
    public Optional<McpToolException> classify(final Throwable failure) {
        McpToolException result = switch (failure) {
            case EditorialCatalogException editorial -> editorial(editorial);
            case EditorialPermissionsPort.UnavailableException _ -> McpToolException.unavailable();
            case SystemInformationNotFoundException _ -> McpToolException.notFound();
            case SystemInformationAccessDeniedException _ -> McpToolException.denied();
            case SystemInformationConflictException _ -> McpToolException.conflict();
            case InvalidSystemInformationException invalid -> McpToolException.invalid(invalid.violations().stream()
                    .map(violation -> violation.field() + ":" + violation.code()).toArray(String[]::new));
            case UserNameTakenException _ -> McpToolException.invalid("name:taken");
            default -> null;
        };
        return Optional.ofNullable(result);
    }

    private static McpToolException editorial(final EditorialCatalogException failure) {
        return switch (failure.reason()) {
            case NOT_FOUND -> McpToolException.notFound();
            case DENIED -> McpToolException.denied();
            case INVALID -> McpToolException.invalid(failure.issues().stream()
                    .map(issue -> issue.field() + ":" + issue.code()).toArray(String[]::new));
            case STALE, CONFLICT -> McpToolException.conflict();
            case UNAVAILABLE -> McpToolException.unavailable();
        };
    }
}
