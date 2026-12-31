/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.mcp;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import de.paladinsinn.torg.codex.application.port.out.EditorialPermissionsPort;
import de.paladinsinn.torg.core.application.systeminformation.InvalidSystemInformationException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationAccessDeniedException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationConflictException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationNotFoundException;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformationViolation;
import de.paladinsinn.torg.core.mcp.api.McpErrorCode;
import de.paladinsinn.torg.core.mcp.api.McpToolException;
import de.paladinsinn.torg.core.security.application.port.in.UserNameTakenException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * The failures of the driving ports as MCP failures: like the editorial admin API, and never with a message.
 */
class CodexMcpExceptionsTest {
    private final CodexMcpExceptions exceptions = new CodexMcpExceptions();

    private McpToolException classified(final Throwable failure) {
        return exceptions.classify(failure).orElseThrow();
    }

    @Test
    void editorialFailuresKeepTheirReason() {
        assertThat(classified(EditorialCatalogException.notFound()).getCode()).isEqualTo(McpErrorCode.NOT_FOUND);
        assertThat(classified(EditorialCatalogException.denied("no")).getCode()).isEqualTo(McpErrorCode.DENIED);
        assertThat(classified(EditorialCatalogException.stale()).getCode()).isEqualTo(McpErrorCode.CONFLICT);
        assertThat(classified(EditorialCatalogException.conflict(List.of())).getCode())
                .isEqualTo(McpErrorCode.CONFLICT);
        assertThat(classified(EditorialCatalogException.unavailable()).getCode()).isEqualTo(McpErrorCode.UNAVAILABLE);
        McpToolException invalid = classified(EditorialCatalogException.invalid(List.of(
                new EditorialCatalog.Issue("name", "required", "protected text"))));
        assertThat(invalid.getCode()).isEqualTo(McpErrorCode.INVALID);
        assertThat(invalid.getViolations()).containsExactly("name:required");
    }

    @Test
    void otherFailuresOfTheCodexAreMapped() {
        assertThat(classified(new EditorialPermissionsPort.UnavailableException()).getCode())
                .isEqualTo(McpErrorCode.UNAVAILABLE);
        assertThat(classified(mock(SystemInformationNotFoundException.class)).getCode())
                .isEqualTo(McpErrorCode.NOT_FOUND);
        assertThat(classified(mock(SystemInformationAccessDeniedException.class)).getCode())
                .isEqualTo(McpErrorCode.DENIED);
        assertThat(classified(mock(SystemInformationConflictException.class)).getCode())
                .isEqualTo(McpErrorCode.CONFLICT);
        assertThat(classified(new InvalidSystemInformationException(List.of(
                new SystemInformationViolation("texts", SystemInformationViolation.REQUIRED, "protected"))))
                .getViolations()).containsExactly("texts:" + SystemInformationViolation.REQUIRED);
        assertThat(classified(mock(UserNameTakenException.class)).getViolations()).containsExactly("name:taken");
    }

    @Test
    void unknownFailuresAreLeftToTorgMcp() {
        assertThat(exceptions.classify(new IllegalStateException(UUID.randomUUID().toString()))).isEmpty();
    }
}
