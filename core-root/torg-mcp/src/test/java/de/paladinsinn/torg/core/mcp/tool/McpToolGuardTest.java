/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.tool;

import static org.assertj.core.api.Assertions.assertThat;

import de.paladinsinn.torg.core.mcp.api.McpAudience;
import de.paladinsinn.torg.core.mcp.api.McpCaller;
import de.paladinsinn.torg.core.mcp.api.McpErrorCode;
import de.paladinsinn.torg.core.mcp.api.McpToolException;
import de.paladinsinn.torg.core.mcp.autoconfigure.TorgMcpProperties;
import de.paladinsinn.torg.core.mcp.security.McpCallers;
import de.paladinsinn.torg.core.mcp.security.McpRateLimiter;
import de.paladinsinn.torg.core.security.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.core.security.application.port.in.IdentityProviderUnavailableException;
import de.paladinsinn.torg.core.security.application.port.in.InvalidProfileException;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccessDeniedException;
import de.paladinsinn.torg.core.security.application.port.in.ProfileHistoryEntryNotFoundException;
import de.paladinsinn.torg.core.security.application.port.in.ProfileNotFoundException;
import de.paladinsinn.torg.core.security.domain.Violation;
import de.paladinsinn.torg.core.security.security.ProfileUnavailableException;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.context.SecurityContextHolder;

class McpToolGuardTest {
    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
    private final McpAccessRegistry rules = new McpAccessRegistry();
    private final McpToolErrors errors = new McpToolErrors(List.of(failure -> failure instanceof ArithmeticException
            ? Optional.of(McpToolException.conflict()) : Optional.empty()));
    private final McpToolGuard guard = new McpToolGuard(rules,
            new McpToolAccess(new TorgMcpProperties(), List.of()),
            new McpRateLimiter(new TorgMcpProperties.RateLimit(), Clock.systemUTC()), errors,
            new McpMetrics(meters, rules), new McpCallers(List.of()), Clock.systemUTC());

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private static McpTransportContext context(final McpCaller caller) {
        return McpTransportContext.create(Map.of(McpCaller.CONTEXT_KEY, caller));
    }

    private static String code(final CallToolResult result) {
        assertThat(result.isError()).isTrue();
        return (String) ((Map<?, ?>) result.structuredContent()).get("code");
    }

    private static CallToolRequest request(final Map<String, Object> arguments) {
        return new CallToolRequest("tool", arguments, null);
    }

    @Test
    void anUnknownToolIsRefused() {
        CallToolResult result = guard.call("tool", McpTransportContext.EMPTY, request(Map.of()),
                (context, request) -> CallToolResult.builder().addTextContent("ran").build());

        assertThat(code(result)).isEqualTo("denied");
        assertThat(meters.find(McpMetrics.TOOL_CALLS).tag("tool", "unknown").tag("caller", "anonymous").timer())
                .isNotNull();
    }

    @Test
    void aReadingToolRunsAndAnUntranslatedFailureLosesItsText() {
        rules.register(McpToolAccessTest.rule(McpAudience.PUBLIC, List.of(), List.of(), false, ""));

        assertThat(guard.call("tool", context(McpToolAccessTest.ANONYMOUS), request(Map.of()),
                (context, request) -> CallToolResult.builder().addTextContent("ran").build()).isError()).isNotEqualTo(
                Boolean.TRUE);
        CallToolResult leaked = guard.call("tool", context(McpToolAccessTest.ANONYMOUS), request(Map.of()),
                (context, request) -> CallToolResult.builder().isError(true).addTextContent("protected").build());
        assertThat(code(leaked)).isEqualTo("error");
        assertThat(leaked.toString()).doesNotContain("protected");
        assertThat(code(guard.call("tool", context(McpToolAccessTest.ANONYMOUS), request(Map.of()),
                (context, request) -> {
                    throw new ArithmeticException("protected");
                }))).isEqualTo("conflict");
    }

    @Test
    void aWritingToolIsLimitedConfirmedAndLogged() {
        rules.register(new McpAccessRule("tool", McpAudience.PROFILE, List.of(), List.of(), true, "id", "", false));
        McpTransportContext admin = context(McpToolAccessTest.ADMIN);

        assertThat(code(guard.call("tool", admin, request(Map.of("id", "1")),
                (context, request) -> CallToolResult.builder().addTextContent("ran").build()))).isEqualTo("invalid");
        assertThat(guard.call("tool", admin, request(Map.of("id", "1", "confirm", "1")),
                (context, request) -> CallToolResult.builder().addTextContent("ran").build()).isError())
                .isNotEqualTo(Boolean.TRUE);
        for (int i = 0; i < TorgMcpProperties.RateLimit.WRITES_PER_MINUTE; i++) {
            guard.call("tool", admin, request(Map.of()), (context, request) -> CallToolResult.builder().build());
        }
        assertThat(code(guard.call("tool", admin, request(Map.of("id", "1", "confirm", "1")),
                (context, request) -> CallToolResult.builder().build()))).isEqualTo("rate_limited");
        assertThat(meters.find(McpMetrics.WRITES).tag("outcome", "success").counter().count()).isEqualTo(1.0);
    }

    @Test
    void theErrorsMapTheKnownExceptions() {
        McpToolErrors builtIn = new McpToolErrors(List.of());
        UUID id = UUID.randomUUID();

        assertThat(builtIn.translate(McpToolException.denied()).getCode()).isEqualTo(McpErrorCode.DENIED);
        assertThat(builtIn.translate(new ProfileNotFoundException(id)).getCode()).isEqualTo(McpErrorCode.NOT_FOUND);
        assertThat(builtIn.translate(new ProfileHistoryEntryNotFoundException(id)).getCode())
                .isEqualTo(McpErrorCode.NOT_FOUND);
        assertThat(builtIn.translate(new ProfileAccessDeniedException("c", id)).getCode())
                .isEqualTo(McpErrorCode.DENIED);
        assertThat(builtIn.translate(new AccessDeniedException("x")).getCode()).isEqualTo(McpErrorCode.DENIED);
        assertThat(builtIn.translate(new ProfileUnavailableException()).getCode())
                .isEqualTo(McpErrorCode.UNAVAILABLE);
        assertThat(builtIn.translate(new BadCredentialsException("x")).getCode()).isEqualTo(McpErrorCode.DENIED);
        assertThat(builtIn.translate(new IdentityProviderUnavailableException("x", null)).getCode())
                .isEqualTo(McpErrorCode.UNAVAILABLE);
        assertThat(builtIn.translate(new ConcurrentChangeException(id, 1L, 2L)).getCode())
                .isEqualTo(McpErrorCode.CONFLICT);
        assertThat(builtIn.translate(new OptimisticLockingFailureException("x")).getCode())
                .isEqualTo(McpErrorCode.CONFLICT);
        assertThat(builtIn.translate(new InvalidProfileException(List.of(new Violation("name", Violation.REQUIRED,
                List.of())))).getViolations()).containsExactly("name:" + Violation.REQUIRED);
        assertThat(builtIn.translate(new IllegalStateException("protected")).getCode()).isEqualTo(McpErrorCode.ERROR);
        assertThat(builtIn.toResult(McpToolException.notFound()).structuredContent()).isEqualTo(Map.of("code",
                "not_found"));
    }
}
