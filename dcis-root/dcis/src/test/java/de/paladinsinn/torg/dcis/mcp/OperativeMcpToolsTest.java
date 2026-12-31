/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp;

import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;
import de.paladinsinn.torg.dcis.api.dto.HistoryChangesDto;
import de.paladinsinn.torg.dcis.api.dto.HistoryEntryDto;
import de.paladinsinn.torg.dcis.api.dto.HistoryPageDto;
import de.paladinsinn.torg.dcis.api.dto.OperativeDetailDto;
import de.paladinsinn.torg.dcis.api.dto.OperativePageDto;
import de.paladinsinn.torg.dcis.api.dto.OperativeWriteDto;
import de.paladinsinn.torg.dcis.api.mapper.ApiContext;
import de.paladinsinn.torg.dcis.api.mapper.HistoryApiMapper;
import de.paladinsinn.torg.dcis.api.mapper.OperativeApiMapper;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.BriefingQuery;
import de.paladinsinn.torg.dcis.application.port.in.HistoryChangeQuery;
import de.paladinsinn.torg.dcis.application.port.in.HistoryChanges;
import de.paladinsinn.torg.dcis.application.port.in.HistoryEntryNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeBriefing;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeFilter;
import de.paladinsinn.torg.dcis.application.port.in.OperativeNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeOwnerCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeReport;
import de.paladinsinn.torg.dcis.application.port.in.ReportQuery;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.support.Factions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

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
 * The operative tools call the ports of the REST API with the caller of the request and map like the REST API.
 */
class OperativeMcpToolsTest {
    private static final UUID ID = UUID.fromString("70000000-0000-4000-8000-000000000011");
    private static final UUID PROFILE = UUID.fromString("70000000-0000-4000-8000-000000000012");
    private static final String HOME = "delphi-council";
    private static final OperativeCaller HANDLER = new OperativeCaller("handler", Set.of("HANDLER"), PROFILE);

    private final OperativeQuery query = mock(OperativeQuery.class);
    private final OperativeCommand command = mock(OperativeCommand.class);
    private final OperativeOwnerCommand owners = mock(OperativeOwnerCommand.class);
    private final HistoryQuery history = mock(HistoryQuery.class);
    private final HistoryChangeQuery changes = mock(HistoryChangeQuery.class);
    private final BriefingQuery briefings = mock(BriefingQuery.class);
    private final ReportQuery reports = mock(ReportQuery.class);
    private final OperativeApiMapper mapper = mock(OperativeApiMapper.class);
    private final HistoryApiMapper historyMapper = mock(HistoryApiMapper.class);
    private final DcisMcpSupport support = mock(DcisMcpSupport.class);
    private final Factions factions = mock(Factions.class);
    private final ApiContext context = mock(ApiContext.class);
    private final OperativeDetailDto detail = mock(OperativeDetailDto.class);
    private final Operative operative = Operative.builder().id(ID).faction(HOME).owner(PROFILE).build();

    private OperativeMcpTools tools;

    @BeforeEach
    void setUp() {
        when(support.caller()).thenReturn(HANDLER);
        when(support.getFactions()).thenReturn(factions);
        when(support.api(HANDLER)).thenReturn(context);
        when(support.getContextPath()).thenReturn("");
        when(factions.resolve(any())).thenReturn(HOME);
        when(query.findByIdForRequest(ID, null)).thenReturn(Optional.of(operative));
        when(mapper.toDetail(operative, context)).thenReturn(detail);
        tools = new OperativeMcpTools(query, command, owners, history, changes, briefings, reports, mapper,
                historyMapper, support);
    }

    @Test
    void theSearchTakesTheFilterAndTheDefaults() {
        Page<Operative> page = new Page<>(List.of(operative), 0, 20, 1);
        OperativePageDto dto = mock(OperativePageDto.class);
        when(query.search(eq(HOME), any(), any())).thenReturn(page);
        when(mapper.toPage(page, context)).thenReturn(dto);

        assertThat(tools.operativesSearch(null, " ", null, null, null, null, null)).isSameAs(dto);
        assertThat(tools.operativesSearch(HOME, "SYN", "core-earth", "alpha", true, 1, 500)).isSameAs(dto);

        verify(query).search(HOME, new OperativeFilter(null, null, null, false), new PageRequest(0, 20));
        verify(query).search(HOME, new OperativeFilter("SYN", "core-earth", ClearanceLevel.fromDb("alpha"), true),
                new PageRequest(1, 100));
    }

    @Test
    void anOperativeIsShownOrNotFound() {
        assertThat(tools.operativeGet(ID, null)).isSameAs(detail);
        assertThatThrownBy(() -> tools.operativeGet(UUID.randomUUID(), HOME))
                .isInstanceOf(OperativeNotFoundException.class);
    }

    @Test
    void aNewOperativeBelongsToTheCaller() {
        OperativeWriteDto body = new OperativeWriteDto("SYN Name", null, null, null, null, null, null, "SYN entry");
        Operative fresh = Operative.builder().faction(HOME).owner(PROFILE).build();
        when(query.newOperative(HOME, PROFILE)).thenReturn(fresh);
        when(mapper.apply(body, fresh, "")).thenReturn(fresh);
        when(command.save(HOME, fresh, "SYN entry", HANDLER)).thenReturn(operative);

        assertThat(tools.operativeCreate(null, body)).isSameAs(detail);
    }

    @Test
    void theChangesUseTheStoredOperative() {
        OperativeWriteDto body = new OperativeWriteDto("SYN Name", null, null, null, null, null, null, "SYN entry");
        UUID owner = UUID.randomUUID();
        when(mapper.apply(body, operative, "")).thenReturn(operative);
        when(command.save(HOME, operative, "SYN entry", HANDLER)).thenReturn(operative);
        when(command.retire(HOME, ID, HANDLER)).thenReturn(operative);
        when(command.reactivate(HOME, ID, HANDLER)).thenReturn(operative);
        when(command.pseudonymize(HOME, ID, HANDLER)).thenReturn(operative);
        when(owners.assignOwner(HOME, ID, owner, "SYN entry", HANDLER)).thenReturn(operative);

        assertThat(tools.operativeUpdate(ID, null, body)).isSameAs(detail);
        assertThat(tools.operativeRetire(ID, null)).isSameAs(detail);
        assertThat(tools.operativeReactivate(ID, null)).isSameAs(detail);
        assertThat(tools.operativeDelete(ID, null, ID.toString())).isSameAs(detail);
        assertThat(tools.operativeAssignOwner(ID, null, owner, "SYN entry")).isSameAs(detail);
    }

    @Test
    void theHistoryAndItsChangesAreThoseOfTheOperative() {
        Page<HistoryEntry> page = new Page<>(List.of(), 0, 20, 0);
        HistoryPageDto dto = mock(HistoryPageDto.class);
        HistoryChanges found = mock(HistoryChanges.class);
        HistoryChangesDto changed = mock(HistoryChangesDto.class);
        UUID entry = UUID.randomUUID();
        when(historyMapper.toType("public")).thenReturn(HistoryType.PUBLIC);
        when(history.history(HistoryOwner.of(operative), HistoryType.PUBLIC, false, new PageRequest(0, 20), HANDLER))
                .thenReturn(page);
        when(historyMapper.toPage(page)).thenReturn(dto);
        when(changes.changes(HistoryOwner.of(operative), entry, HANDLER)).thenReturn(Optional.of(found));
        when(historyMapper.toChangesDto(found)).thenReturn(changed);

        assertThat(tools.operativeHistory(ID, null, "public", null, null, null)).isSameAs(dto);
        assertThat(tools.operativeHistoryChanges(ID, entry, null)).isSameAs(changed);
        assertThatThrownBy(() -> tools.operativeHistoryChanges(ID, UUID.randomUUID(), null))
                .isInstanceOf(HistoryEntryNotFoundException.class);
    }

    @Test
    void aManualEntryIsAdded() {
        HistoryEntry entry = HistoryEntry.builder().data("SYN").build();
        HistoryEntryDto dto = mock(HistoryEntryDto.class);
        when(historyMapper.toType("private")).thenReturn(HistoryType.PRIVATE);
        when(command.addHistory(operative, HistoryType.PRIVATE, "SYN", HANDLER)).thenReturn(entry);
        when(historyMapper.toDto(entry)).thenReturn(dto);

        assertThat(tools.operativeHistoryAdd(ID, null, "private", "SYN")).isSameAs(dto);
    }

    @Test
    void theBriefingsAndReportsOfAnOperativeComeFromTheUseCases() {
        Page<OperativeBriefing> briefed = new Page<>(List.of(), 0, 20, 0);
        Page<OperativeReport> reported = new Page<>(List.of(), 0, 20, 0);
        when(briefings.briefingsOfOperative(ID, null, true, new PageRequest(0, 20), HANDLER)).thenReturn(briefed);
        when(reports.reportsOfOperative(ID, HOME, false, new PageRequest(2, 5), HANDLER)).thenReturn(reported);

        assertThat(tools.operativeBriefings(ID, null, true, null, null)).isSameAs(briefed);
        assertThat(tools.operativeReports(ID, HOME, null, 2, 5)).isSameAs(reported);
    }
}
