/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.DebriefCommand;
import de.paladinsinn.torg.dcis.application.port.in.DebriefFilter;
import de.paladinsinn.torg.dcis.application.port.in.DebriefNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.DebriefQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.Debrief;
import de.paladinsinn.torg.dcis.mcp.dto.DebriefMcpWriteDto;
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
 * The debrief tools call the ports of the pages with the caller of the request.
 */
class DebriefMcpToolsTest {
    private static final UUID ID = UUID.fromString("70000000-0000-4000-8000-000000000091");
    private static final UUID BRIEFING = UUID.fromString("70000000-0000-4000-8000-000000000092");
    private static final String HOME = "delphi-council";
    private static final OperativeCaller COMMANDER = new OperativeCaller("commander", Set.of("COMMANDER"),
            UUID.randomUUID());

    private final DebriefQuery query = mock(DebriefQuery.class);
    private final DebriefCommand command = mock(DebriefCommand.class);
    private final DcisMcpSupport support = mock(DcisMcpSupport.class);
    private final Factions factions = mock(Factions.class);
    private final Debrief debrief = Debrief.builder().id(ID).version(1).briefing(BRIEFING).build();

    private DebriefMcpTools tools;

    @BeforeEach
    void setUp() {
        when(support.caller()).thenReturn(COMMANDER);
        when(support.getFactions()).thenReturn(factions);
        when(factions.resolve(any())).thenReturn(HOME);
        when(query.findByIdForRequest(ID, null, false, COMMANDER)).thenReturn(Optional.of(debrief));
        tools = new DebriefMcpTools(query, command, new DcisMcpMapperImpl(), support);
    }

    @Test
    void theDebriefsAreSearchedAndShown() {
        when(query.search(HOME, new DebriefFilter(BRIEFING, true), new PageRequest(0, 20), COMMANDER))
                .thenReturn(new Page<>(List.of(debrief), 0, 20, 1));
        when(query.findByBriefing(BRIEFING, null, COMMANDER)).thenReturn(Optional.of(debrief));

        assertThat(tools.debriefsSearch(null, BRIEFING, true, null, null).content()).hasSize(1);
        assertThat(tools.debriefGet(ID, null, null).briefing()).isEqualTo(BRIEFING);
        assertThat(tools.debriefOfBriefing(BRIEFING, null).id()).isEqualTo(ID);
        assertThatThrownBy(() -> tools.debriefGet(ID, null, true)).isInstanceOf(DebriefNotFoundException.class);
        assertThatThrownBy(() -> tools.debriefOfBriefing(ID, null)).isInstanceOf(DebriefNotFoundException.class);
    }

    @Test
    void theWritesUseTheCaller() {
        DebriefMcpWriteDto body = new DebriefMcpWriteDto(null, "good", "SYN", List.of(), "SYN entry");
        when(command.create(eq(null), eq(BRIEFING), any(), eq("SYN entry"), eq(COMMANDER))).thenReturn(debrief);
        when(command.update(eq(null), eq(ID), any(), eq("SYN entry"), eq(COMMANDER))).thenReturn(debrief);

        assertThat(tools.debriefCreate(BRIEFING, null, body).id()).isEqualTo(ID);
        assertThat(tools.debriefUpdate(ID, null, body).id()).isEqualTo(ID);
        assertThat(tools.debriefDelete(ID, null, ID.toString())).isEqualTo(ID.toString());
        assertThat(tools.debriefRestore(ID, null).id()).isEqualTo(ID);
        verify(command).delete(null, ID, COMMANDER);
        verify(command).restore(null, ID, COMMANDER);
    }
}
