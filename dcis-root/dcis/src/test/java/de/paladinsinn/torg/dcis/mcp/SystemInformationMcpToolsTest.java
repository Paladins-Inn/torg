/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp;

import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCaller;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCommand;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationDraft;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationNotFoundException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationPage;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationQuery;
import de.paladinsinn.torg.core.content.systeminformation.TorgSystemInformationProperties;
import de.paladinsinn.torg.core.content.systeminformation.api.SystemInformationAuthorResolver;
import de.paladinsinn.torg.core.content.systeminformation.api.SystemInformationDetailDto;
import de.paladinsinn.torg.core.content.systeminformation.api.SystemInformationDtoMapper;
import de.paladinsinn.torg.core.content.systeminformation.api.SystemInformationPageDto;
import de.paladinsinn.torg.core.content.systeminformation.api.SystemInformationWriteDto;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformation;
import de.paladinsinn.torg.core.mcp.api.McpErrorCode;
import de.paladinsinn.torg.core.mcp.api.McpToolException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.mcp.dto.SystemInformationMcpWriteDto;
import de.paladinsinn.torg.dcis.mcp.dto.SystemInformationShownMcpDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The tools of the system information call the ports of the REST API with an admin caller and its author name.
 */
class SystemInformationMcpToolsTest {
    private static final UUID ID = UUID.fromString("70000000-0000-4000-8000-0000000000d1");
    private static final Instant NOW = Instant.parse("2027-01-01T10:00:00Z");
    private static final OffsetDateTime NOW_UTC = NOW.atOffset(ZoneOffset.UTC);
    private static final SystemInformationCaller ADMIN = new SystemInformationCaller("SYN Admin", true);

    private final SystemInformationQuery query = mock(SystemInformationQuery.class);
    private final SystemInformationCommand command = mock(SystemInformationCommand.class);
    private final SystemInformationDtoMapper mapper = mock(SystemInformationDtoMapper.class);
    private final SystemInformationAuthorResolver authors = mock(SystemInformationAuthorResolver.class);
    private final TorgSystemInformationProperties properties = new TorgSystemInformationProperties();
    private final DcisMcpSupport support = mock(DcisMcpSupport.class);
    private final SystemInformation message = mock(SystemInformation.class);
    private final SystemInformationDetailDto detail = new SystemInformationDetailDto(ID, "shown", Map.of("en", "SYN"),
            "2027-01-01T00:00:00Z", null, true, null, null, null, 3L, "SYN Admin");

    private SystemInformationMcpTools tools;

    @BeforeEach
    void setUp() {
        TestingAuthenticationToken authentication = new TestingAuthenticationToken("admin", null, "ROLE_ADMIN");
        when(message.getId()).thenReturn(ID);
        when(support.authentication()).thenReturn(authentication);
        when(support.caller()).thenReturn(new OperativeCaller("admin", Set.of("ADMIN"), UUID.randomUUID()));
        when(authors.authorName(authentication)).thenReturn("SYN Admin");
        when(mapper.toDetail(message, NOW_UTC)).thenReturn(detail);
        tools = new SystemInformationMcpTools(query, command, mapper, authors, properties, support,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void theShownMessageCarriesOnlyItsTexts() {
        when(query.findShown()).thenReturn(Optional.of(message));

        assertThat(tools.systemInformationShown()).isEqualTo(new SystemInformationShownMcpDto(Map.of("en", "SYN"),
                "2027-01-01T00:00:00Z", null));

        when(query.findShown()).thenReturn(Optional.empty());
        assertThat(catchThrowableOfType(McpToolException.class, tools::systemInformationShown).getCode())
                .isEqualTo(McpErrorCode.NOT_FOUND);
    }

    @Test
    void theAdminReadsTheCurrentMessageTheHistoryAndAMessage() {
        SystemInformationPage page = mock(SystemInformationPage.class);
        SystemInformationPageDto dto = mock(SystemInformationPageDto.class);
        when(query.findCurrent()).thenReturn(Optional.of(message));
        when(query.findHistory(0, 20, ADMIN)).thenReturn(page);
        when(mapper.toPage(page, "en")).thenReturn(dto);
        when(query.findById(ID, ADMIN)).thenReturn(Optional.of(message));

        assertThat(tools.systemInformationCurrent()).isSameAs(detail);
        assertThat(tools.systemInformationHistory(null, null)).isSameAs(dto);
        assertThat(tools.systemInformationGet(ID)).isSameAs(detail);
        assertThatThrownBy(() -> tools.systemInformationGet(UUID.randomUUID()))
                .isInstanceOf(SystemInformationNotFoundException.class);

        when(query.findCurrent()).thenReturn(Optional.empty());
        assertThatThrownBy(tools::systemInformationCurrent).isInstanceOf(McpToolException.class);
    }

    @Test
    void theAdminPublishesAndEditsWithTheVersion() {
        SystemInformationWriteDto body = new SystemInformationWriteDto(Map.of("en", "SYN"), null, null, 3L);
        SystemInformationMcpWriteDto input = new SystemInformationMcpWriteDto(Map.of("en", "SYN"), null, null, 3L);
        SystemInformationDraft draft = new SystemInformationDraft(Map.of("en", "SYN"), null, null);
        when(mapper.toDraft(body)).thenReturn(draft);
        when(command.publish(draft, ADMIN)).thenReturn(message);
        when(command.edit(ID, 3L, draft, ADMIN)).thenReturn(message);

        assertThat(tools.systemInformationPublish(input)).isSameAs(detail);
        assertThat(tools.systemInformationEdit(ID, input)).isSameAs(detail);
    }

    @Test
    void onlyTheCurrentMessageIsWithdrawn() {
        when(query.findCurrent()).thenReturn(Optional.of(message));

        assertThat(tools.systemInformationWithdraw(ID, ID.toString())).isEqualTo(ID.toString());
        verify(command).withdraw(ADMIN);

        SystemInformationMcpTools other = new SystemInformationMcpTools(query, mock(SystemInformationCommand.class),
                mapper, authors, properties, support, Clock.systemUTC());
        assertThat(catchThrowableOfType(McpToolException.class,
                () -> other.systemInformationWithdraw(UUID.randomUUID(), null)).getCode())
                .isEqualTo(McpErrorCode.CONFLICT);
        when(query.findCurrent()).thenReturn(Optional.empty());
        assertThat(catchThrowableOfType(McpToolException.class,
                () -> other.systemInformationWithdraw(ID, null)).getCode()).isEqualTo(McpErrorCode.NOT_FOUND);
    }

    @Test
    void theApplicationCreatesTheMapperOfTheRestApi() {
        when(query.findShown()).thenReturn(Optional.empty());
        SystemInformationMcpTools wired = new SystemInformationMcpTools(query, command, authors, properties, support,
                Clock.systemUTC());

        assertThat(catchThrowableOfType(McpToolException.class, wired::systemInformationShown).getCode())
                .isEqualTo(McpErrorCode.NOT_FOUND);
    }

    @Test
    void aCallerWithoutTheRoleIsNoAdminOfTheUseCase() {
        when(support.caller()).thenReturn(OperativeCaller.anonymous());
        SystemInformationCaller visitor = new SystemInformationCaller("SYN Admin", false);
        when(query.findById(ID, visitor)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> tools.systemInformationGet(ID)).isInstanceOf(SystemInformationNotFoundException.class);
        verifyNoInteractions(command);
    }
}
