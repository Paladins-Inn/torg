/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.mcp;

import de.paladinsinn.torg.codex.application.port.in.CatalogRepeatCommand;
import de.paladinsinn.torg.codex.systeminformation.CodexSystemInformationCallers;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCaller;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCommand;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationPage;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationQuery;
import de.paladinsinn.torg.core.content.systeminformation.api.SystemInformationDtoMapperImpl;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformation;
import de.paladinsinn.torg.core.mcp.api.McpErrorCode;
import de.paladinsinn.torg.core.mcp.api.McpToolException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The MCP tools of the system information and of the catalog events with mocked ports: the message that the pages
 * show, the maintenance of the administrators with the version of ADR-059, and the withdrawal of only the current
 * message.
 */
class CodexSystemInformationToolsTest {
    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-00000000515a");
    private static final Instant NOW = Instant.parse("2026-12-31T12:00:00Z");
    private final SystemInformationQuery query = mock(SystemInformationQuery.class);
    private final SystemInformationCommand command = mock(SystemInformationCommand.class);
    private final CodexSystemInformationCallers callers = mock(CodexSystemInformationCallers.class);
    private final SystemInformationCaller admin = new SystemInformationCaller("admin", true);
    private final SystemInformation message = SystemInformation.builder().id(ID).texts(Map.of("en", "Maintenance"))
            .build();
    private final CodexSystemInformationTools tools = new CodexSystemInformationTools(query, command, callers,
            new SystemInformationDtoMapperImpl(), "en", Clock.fixed(NOW, ZoneOffset.UTC));

    @BeforeEach
    void caller() {
        when(callers.current()).thenReturn(admin);
    }

    @Test
    void theShownMessageOrNone() {
        when(query.findShown()).thenReturn(Optional.of(message)).thenReturn(Optional.empty());

        assertThat(tools.systemInformationCurrent().message()).isNotNull();
        assertThat(tools.systemInformationCurrent().message()).isNull();
    }

    @Test
    void theAdministratorsListAndReadTheMessages() {
        when(query.findHistory(0, 20, admin)).thenReturn(new SystemInformationPage(List.of(message), 0, 20, 1));
        when(query.findHistory(1, 100, admin)).thenReturn(new SystemInformationPage(List.of(), 1, 100, 1));
        when(query.findById(ID, admin)).thenReturn(Optional.of(message));
        when(query.findById(UUID.fromString("00000000-0000-0000-0000-000000000000"), admin))
                .thenReturn(Optional.empty());

        assertThat(tools.systemInformationList(null, null).content()).hasSize(1);
        assertThat(tools.systemInformationList(1, 500).content()).isEmpty();
        assertThat(tools.systemInformationGet(ID).id()).isEqualTo(ID);
        assertThatThrownBy(() -> tools.systemInformationGet(UUID.fromString("00000000-0000-0000-0000-000000000000")))
                .isInstanceOfSatisfying(McpToolException.class,
                        failure -> assertThat(failure.getCode()).isEqualTo(McpErrorCode.NOT_FOUND));
    }

    @Test
    void publishAndEditPassTheDraftAndTheVersion() {
        when(command.publish(any(), eq(admin))).thenReturn(message);
        when(command.edit(eq(ID), eq(3L), any(), eq(admin))).thenReturn(message);

        assertThat(tools.systemInformationPublish(Map.of("en", "Maintenance"), null, null).id()).isEqualTo(ID);
        assertThat(tools.systemInformationEdit(ID, 3L, Map.of("en", "Maintenance"), "2026-12-31T13:00:00Z", null)
                .id()).isEqualTo(ID);
    }

    @Test
    void onlyTheCurrentMessageIsWithdrawn() {
        UUID other = UUID.randomUUID();
        when(query.findCurrent()).thenReturn(Optional.of(message));
        when(command.withdraw(admin)).thenReturn(Optional.of(message)).thenReturn(Optional.empty());

        assertThat(tools.systemInformationWithdraw(ID, ID.toString()))
                .isEqualTo(new CodexMcpResults.Done(ID.toString(), "withdrawn"));
        assertThatThrownBy(() -> tools.systemInformationWithdraw(ID, ID.toString()))
                .isInstanceOf(McpToolException.class);
        assertThatThrownBy(() -> tools.systemInformationWithdraw(other, other.toString()))
                .isInstanceOf(McpToolException.class);
        verify(command, org.mockito.Mockito.times(2)).withdraw(admin);
    }

    @Test
    void withoutACurrentMessageNothingIsWithdrawn() {
        when(query.findCurrent()).thenReturn(Optional.empty());

        assertThatThrownBy(() -> tools.systemInformationWithdraw(ID, ID.toString()))
                .isInstanceOf(McpToolException.class);
        verify(command, never()).withdraw(any());
    }

    @Test
    void theCatalogEventsAreSentAgain() {
        CatalogRepeatCommand repeat = mock(CatalogRepeatCommand.class);
        when(repeat.repeatAll()).thenReturn(7);

        assertThat(new CodexCatalogEventTools(repeat).catalogEventsResend()).isEqualTo(new CodexMcpResults.Sent(7));
    }
}
