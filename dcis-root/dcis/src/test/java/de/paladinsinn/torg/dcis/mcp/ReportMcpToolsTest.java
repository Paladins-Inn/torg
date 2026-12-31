/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.ReportCommand;
import de.paladinsinn.torg.dcis.application.port.in.ReportFilter;
import de.paladinsinn.torg.dcis.application.port.in.ReportNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.ReportQuery;
import de.paladinsinn.torg.dcis.domain.model.OutcomeLevel;
import de.paladinsinn.torg.dcis.domain.model.Report;
import de.paladinsinn.torg.dcis.mcp.dto.McpPage;
import de.paladinsinn.torg.dcis.mcp.dto.ReportMcpDto;
import de.paladinsinn.torg.dcis.mcp.dto.ReportMcpWriteDto;
import de.paladinsinn.torg.dcis.support.Factions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The report tools call the ports of the pages with the caller of the request.
 */
class ReportMcpToolsTest {
    private static final UUID ID = UUID.fromString("70000000-0000-4000-8000-000000000081");
    private static final UUID OPERATIVE = UUID.fromString("70000000-0000-4000-8000-000000000082");
    private static final String HOME = "delphi-council";
    private static final OperativeCaller COMMANDER = new OperativeCaller("commander", Set.of("COMMANDER"),
            UUID.randomUUID());

    private final ReportQuery query = mock(ReportQuery.class);
    private final ReportCommand command = mock(ReportCommand.class);
    private final DcisMcpSupport support = mock(DcisMcpSupport.class);
    private final Factions factions = mock(Factions.class);
    private final Report report = Report.builder().id(ID).version(1).name("SYN").faction(HOME).build();

    private ReportMcpTools tools;

    @BeforeEach
    void setUp() {
        when(support.caller()).thenReturn(COMMANDER);
        when(support.getFactions()).thenReturn(factions);
        when(support.getContextPath()).thenReturn("");
        when(factions.resolve(any())).thenReturn(HOME);
        when(query.findByIdForRequest(ID, null, false, COMMANDER)).thenReturn(Optional.of(report));
        when(query.participants(ID, null, false, COMMANDER)).thenReturn(List.of());
        tools = new ReportMcpTools(query, command, new DcisMcpMapperImpl(), support);
    }

    @Test
    void theSearchListsTheReportsWithoutParticipants() {
        when(query.search(HOME, new ReportFilter(null, null, null, false), new PageRequest(0, 20), COMMANDER))
                .thenReturn(new Page<>(List.of(report), 0, 20, 1));

        McpPage<ReportMcpDto> page = tools.reportsSearch(null, null, null, null, null, null, null);

        assertThat(page.content()).extracting(ReportMcpDto::name).containsExactly("SYN");
    }

    @Test
    void aReportIsShownOrNotFound() {
        assertThat(tools.reportGet(ID, null, false).id()).isEqualTo(ID);
        assertThatThrownBy(() -> tools.reportGet(ID, null, true)).isInstanceOf(ReportNotFoundException.class);
    }

    @Test
    void aNewReportBelongsToTheFactionAndAnUpdateKeepsIt() {
        ReportMcpWriteDto body = new ReportMcpWriteDto("SYN", null, null, null, null, "good", null, "SYN entry");
        when(command.create(any(), eq("SYN entry"), eq(COMMANDER))).thenReturn(report);

        assertThat(tools.reportCreate(body).id()).isEqualTo(ID);
        assertThat(tools.reportUpdate(ID, null, body).id()).isEqualTo(ID);

        ArgumentCaptor<Report> created = ArgumentCaptor.forClass(Report.class);
        verify(command).create(created.capture(), eq("SYN entry"), eq(COMMANDER));
        assertThat(created.getValue().getFaction()).isEqualTo(HOME);
        assertThat(created.getValue().getSuccess()).isEqualTo(OutcomeLevel.GOOD);
        verify(command).update(eq(HOME), eq(ID), any(), eq("SYN entry"), eq(COMMANDER));
    }

    @Test
    void deleteRestoreAndTheRegistrationsUseTheCaller() {
        String id = ID.toString();
        assertThat(tools.reportDelete(ID, null, id)).isEqualTo(id);
        assertThat(tools.reportRestore(ID, null).id()).isEqualTo(ID);
        assertThat(tools.reportRegister(ID, HOME, OPERATIVE)).isEqualTo(id);
        assertThat(tools.reportUnregister(ID, HOME, OPERATIVE)).isEqualTo(id);
        assertThat(tools.reportConfirm(ID, HOME, OPERATIVE, null, true)).isEqualTo(id);
        assertThat(tools.reportDecline(ID, HOME, OPERATIVE)).isEqualTo(id);
        assertThat(tools.reportRateOperative(ID, HOME, OPERATIVE, "SYN", "outstanding")).isEqualTo(id);

        verify(command).delete(null, ID, COMMANDER);
        verify(command).restore(null, ID, COMMANDER);
        verify(command).register(HOME, ID, OPERATIVE, COMMANDER);
        verify(command).unregister(HOME, ID, OPERATIVE, COMMANDER);
        verify(command).confirm(HOME, ID, OPERATIVE, false, true, COMMANDER);
        verify(command).decline(HOME, ID, OPERATIVE, COMMANDER);
        verify(command).debrief(HOME, ID, OPERATIVE, "SYN", OutcomeLevel.OUTSTANDING, COMMANDER);
    }
}
