/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp;

import de.paladinsinn.torg.dcis.api.dto.MissionDetailDto;
import de.paladinsinn.torg.dcis.api.dto.MissionPageDto;
import de.paladinsinn.torg.dcis.api.dto.MissionWriteDto;
import de.paladinsinn.torg.dcis.api.mapper.MissionApiMapper;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.BriefingQuery;
import de.paladinsinn.torg.dcis.application.port.in.MissionCommand;
import de.paladinsinn.torg.dcis.application.port.in.MissionFilter;
import de.paladinsinn.torg.dcis.application.port.in.MissionNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.MissionQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.ParticipantTile;
import de.paladinsinn.torg.dcis.application.port.in.ProfileName;
import de.paladinsinn.torg.dcis.domain.model.Mission;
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
 * The mission tools call the ports of the REST API with the caller of the request and map like the REST API.
 */
class MissionMcpToolsTest {
    private static final UUID ID = UUID.fromString("70000000-0000-4000-8000-000000000031");
    private static final String HOME = "delphi-council";
    private static final OperativeCaller ORGA = new OperativeCaller("orga", Set.of("ORGA"), UUID.randomUUID());

    private final MissionQuery query = mock(MissionQuery.class);
    private final MissionCommand command = mock(MissionCommand.class);
    private final BriefingQuery briefings = mock(BriefingQuery.class);
    private final MissionApiMapper mapper = mock(MissionApiMapper.class);
    private final DcisMcpSupport support = mock(DcisMcpSupport.class);
    private final Factions factions = mock(Factions.class);
    private final MissionDetailDto detail = mock(MissionDetailDto.class);
    private final Mission mission = Mission.builder().id(ID).version(2).name("SYN").faction(HOME).build();

    private MissionMcpTools tools;

    @BeforeEach
    void setUp() {
        when(support.caller()).thenReturn(ORGA);
        when(support.getFactions()).thenReturn(factions);
        when(support.getContextPath()).thenReturn("");
        when(factions.resolve(any())).thenReturn(HOME);
        when(mapper.toDetail(mission, "")).thenReturn(detail);
        tools = new MissionMcpTools(query, command, briefings, mapper, support);
    }

    @Test
    void theSearchTakesTheFilter() {
        Page<Mission> page = new Page<>(List.of(mission), 0, 20, 1);
        MissionPageDto dto = mock(MissionPageDto.class);
        when(query.search(eq(HOME), any(), any(), eq(ORGA))).thenReturn(page);
        when(mapper.toPage(page, "")).thenReturn(dto);

        assertThat(tools.missionsSearch(null, "SYN", true, 1, 10)).isSameAs(dto);
        verify(query).search(HOME, new MissionFilter("SYN", true), new PageRequest(1, 10), ORGA);
    }

    @Test
    void aMissionIsShownOrNotFound() {
        when(query.findByIdForRequest(ID, null, true, ORGA)).thenReturn(Optional.of(mission));

        assertThat(tools.missionGet(ID, null, true)).isSameAs(detail);
        assertThatThrownBy(() -> tools.missionGet(ID, null, false)).isInstanceOf(MissionNotFoundException.class);
    }

    @Test
    void aNewMissionHasNoVersion() {
        MissionWriteDto body = new MissionWriteDto("SYN", null, null, null, null, null, null, null, null, null, null,
                "SYN entry", null);
        Mission draft = Mission.builder().faction(HOME).build();
        when(query.newMission(HOME)).thenReturn(draft);
        when(mapper.apply(body, draft, "")).thenReturn(mission);
        when(command.create(any(), eq("SYN entry"), eq(ORGA))).thenReturn(mission);

        assertThat(tools.missionCreate(null, body)).isSameAs(detail);

        ArgumentCaptor<Mission> created = ArgumentCaptor.forClass(Mission.class);
        verify(command).create(created.capture(), eq("SYN entry"), eq(ORGA));
        assertThat(created.getValue().getVersion()).isNull();
    }

    @Test
    void theChangesUseTheStoredMission() {
        MissionWriteDto body = new MissionWriteDto("SYN", null, null, null, null, null, null, null, null, null, null,
                "SYN entry", null);
        when(query.findByIdForRequest(ID, HOME, false, ORGA)).thenReturn(Optional.of(mission));
        when(mapper.apply(body, mission, "")).thenReturn(mission);
        when(command.update(HOME, ID, mission, null, "SYN entry", ORGA)).thenReturn(mission);
        when(command.assignFactions(HOME, ID, Set.of(HOME), ORGA)).thenReturn(mission);
        when(command.assignFactions(null, ID, Set.of(), ORGA)).thenReturn(mission);
        when(command.restore(null, ID, ORGA)).thenReturn(mission);

        assertThat(tools.missionUpdate(ID, HOME, body)).isSameAs(detail);
        assertThat(tools.missionAssignFactions(ID, HOME, List.of(HOME))).isSameAs(detail);
        assertThat(tools.missionAssignFactions(ID, null, null)).isSameAs(detail);
        assertThat(tools.missionDelete(ID, null, ID.toString())).isEqualTo(ID.toString());
        assertThat(tools.missionRestore(ID, null)).isSameAs(detail);
        verify(command).delete(null, ID, ORGA);
    }

    @Test
    void theOperativesAndCommandersOfAMissionComeFromTheBriefings() {
        List<ParticipantTile> tiles = List.of();
        List<ProfileName> commanders = List.of(new ProfileName(UUID.randomUUID(), "SYN"));
        when(briefings.operativesOfMission(ID, HOME, ORGA)).thenReturn(tiles);
        when(briefings.commandersOfMission(ID, HOME, ORGA)).thenReturn(commanders);

        assertThat(tools.missionOperatives(ID, null)).isSameAs(tiles);
        assertThat(tools.missionCommanders(ID, null)).isSameAs(commanders);
    }
}
