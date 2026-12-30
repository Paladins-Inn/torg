/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.tool;

import de.paladinsinn.torg.core.mcp.api.McpErrorCode;
import de.paladinsinn.torg.core.mcp.api.McpExceptionClassifier;
import de.paladinsinn.torg.core.mcp.api.McpToolException;
import de.paladinsinn.torg.core.security.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.core.security.application.port.in.IdentityProviderUnavailableException;
import de.paladinsinn.torg.core.security.application.port.in.InvalidProfileException;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccessDeniedException;
import de.paladinsinn.torg.core.security.application.port.in.ProfileHistoryEntryNotFoundException;
import de.paladinsinn.torg.core.security.application.port.in.ProfileNotFoundException;
import de.paladinsinn.torg.core.security.security.ProfileUnavailableException;
import io.modelcontextprotocol.spec.McpSchema;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Maps the failures of MCP tools to tool results (ADR-070). The classifiers of the application come first, then the
 * rules of torg-mcp for Spring Security, concurrent changes, and the user profiles of torg-security. Any other exception
 * answers {@link McpErrorCode#ERROR} and is logged at {@code WARN}. A result carries the code and the codes of the
 * violations, never the message of an exception.
 */
@Slf4j
public class McpToolErrors {
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final List<McpExceptionClassifier> classifiers;

    /**
     * @param classifiers the classifiers of the application, in their order.
     */
    public McpToolErrors(final List<McpExceptionClassifier> classifiers) {
        this.classifiers = List.copyOf(classifiers);
    }

    /**
     * @param failure the exception of a tool.
     * @return the failure to answer.
     */
    public McpToolException translate(final Throwable failure) {
        if (failure instanceof McpToolException known) {
            return known;
        }
        for (McpExceptionClassifier classifier : classifiers) {
            Optional<McpToolException> classified = classifier.classify(failure);
            if (classified.isPresent()) {
                return classified.get();
            }
        }
        return builtIn(failure).orElseGet(() -> {
            log.atWarn().addKeyValue("event.action", "mcp-tool-failure")
                    .addKeyValue("error.type", failure.getClass().getName())
                    .setCause(failure).log("An MCP tool failed with an unexpected exception.");
            return new McpToolException(McpErrorCode.ERROR);
        });
    }

    /**
     * @param failure the failure.
     * @return the tool result with {@code isError}, the code, and the violations as structured content and as text.
     */
    public McpSchema.CallToolResult toResult(final McpToolException failure) {
        Map<String, Object> content = new LinkedHashMap<>();
        content.put("code", failure.getCode().getCode());
        if (!failure.getViolations().isEmpty()) {
            content.put("violations", failure.getViolations());
        }
        return McpSchema.CallToolResult.builder().isError(true).structuredContent(content)
                .addTextContent(JSON.writeValueAsString(content)).build();
    }

    private static Optional<McpToolException> builtIn(final Throwable failure) {
        McpToolException result = switch (failure) {
            case ProfileNotFoundException _ -> McpToolException.notFound();
            case ProfileHistoryEntryNotFoundException _ -> McpToolException.notFound();
            case ProfileAccessDeniedException _ -> McpToolException.denied();
            case AccessDeniedException _ -> McpToolException.denied();
            case ProfileUnavailableException _ -> McpToolException.unavailable();
            case AuthenticationException _ -> McpToolException.denied();
            case IdentityProviderUnavailableException _ -> McpToolException.unavailable();
            case ConcurrentChangeException _ -> McpToolException.conflict();
            case ConcurrencyFailureException _ -> McpToolException.conflict();
            case InvalidProfileException invalid -> McpToolException.invalid(invalid.getViolations().stream()
                    .map(violation -> violation.field() + ":" + violation.code()).toArray(String[]::new));
            default -> null;
        };
        return Optional.ofNullable(result);
    }
}
