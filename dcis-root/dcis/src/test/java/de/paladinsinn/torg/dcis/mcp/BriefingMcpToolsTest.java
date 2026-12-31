/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp;

import de.paladinsinn.torg.dcis.api.dto.BriefingHandlerBlocksDto;
import de.paladinsinn.torg.dcis.api.dto.OperativeSummaryDto;
import de.paladinsinn.torg.dcis.api.mapper.ApiContext;
import de.paladinsinn.torg.dcis.api.mapper.BriefingHandlerBlockApiMapper;
import de.paladinsinn.torg.dcis.api.mapper.OperativeApiMapper;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.BriefingCommand;
import de.paladinsinn.torg.dcis.application.port.in.BriefingFilter;
import de.paladinsinn.torg.dcis.application.port.in.BriefingHandlerBlockCommand;
import de.paladinsinn.torg.dcis.application.port.in.BriefingHandlerBlockQuery;
import de.paladinsinn.torg.dcis.application.port.in.BriefingNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.BriefingQuery;
import de.paladinsinn.torg.dcis.application.port.in.BriefingTeaser;
import de.paladinsinn.torg.dcis.application.port.in.BulletinBoardQuery;
import de.paladinsinn.torg.dcis.application.port.in.HandlerEntry;
import de.paladinsinn.torg.dcis.application.port.in.NoteTeaser;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.ParticipantTile;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.mcp.dto.BriefingMcpDto;
import de.paladinsinn.torg.dcis.mcp.dto.BriefingMcpWriteDto;
import de.paladinsinn.torg.dcis.mcp.dto.BulletinBoardMcpDto;
import de.paladinsinn.torg.dcis.mcp.dto.McpPage;
import de.paladinsinn.torg.dcis.support.Factions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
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
 * The briefing tools call the ports of the pages and of the REST API of the blocked handlers with the caller of the
 * request.
 */
class BriefingMcpToolsTest {
    private static final UUID ID = UUID.fromString("70000000-0000-4000-8000-000000000071");
    private static final UUID MISSION = UUID.fromString("70000000-0000-4000-8000-000000000072");
    private static final UUID OPERATIVE = UUID.fromString("70000000-0000-4000-8000-000000000073");
    private static final String HOME = "delphi-council";
    private static final Instant NOW = Instant.parse("2027-01-01T10:00:00Z");
    private static final OperativeCaller COMMANDER = new OperativeCaller("commander", Set.of("COMMANDER"),
            UUID.randomUUID());

    private final BriefingQuery query = mock(BriefingQuery.class);
    private final BriefingCommand command = mock(BriefingCommand.class);
    private final BriefingHandlerBlockQuery blocks = mock(BriefingHandlerBlockQuery.class);
    private final BriefingHandlerBlockCommand blockCommand = mock(BriefingHandlerBlockCommand.class);
    private final BulletinBoardQuery board = mock(BulletinBoardQuery.class);
    private final BriefingHandlerBlockApiMapper blockMapper = mock(BriefingHandlerBlockApiMapper.class);
    private final OperativeApiMapper operatives = mock(OperativeApiMapper.class);
    private final DcisMcpSupport support = mock(DcisMcpSupport.class);
    private final Factions factions = mock(Factions.class);
    private final Briefing briefing = Briefing.builder().id(ID).version(2).mission(MISSION).faction(HOME).build();
    private final List<ParticipantTile> tiles = List.of();

    private BriefingMcpTools tools;

    @BeforeEach
    void setUp() {
        when(support.caller()).thenReturn(COMMANDER);
        when(support.getFactions()).thenReturn(factions);
        when(factions.resolve(any())).thenReturn(HOME);
        when(query.findByIdForRequest(ID, null, false, COMMANDER)).thenReturn(Optional.of(briefing));
        when(query.participants(ID, null, false, COMMANDER)).thenReturn(tiles);
        tools = new BriefingMcpTools(query, command, blocks, blockCommand, board, new DcisMcpMapperImpl(),
                blockMapper, operatives, support, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void theBulletinBoardShowsTheNotesAndTheOpenBriefingsOfNow() {
        OffsetDateTime now = NOW.atOffset(ZoneOffset.UTC);
        List<NoteTeaser> notes = List.of(new NoteTeaser(ID, "SYN", now, now, null, null));
        BriefingTeaser teaser = new BriefingTeaser(ID, "SYN", now, "Here", 3, null);
        when(board.activeNotes(HOME, now)).thenReturn(notes);
        when(board.openBriefings(HOME, now, new PageRequest(0, 20), COMMANDER))
                .thenReturn(new Page<>(List.of(teaser), 0, 20, 1));

        BulletinBoardMcpDto result = tools.bulletinBoard(null, null, null);

        assertThat(result.notes()).isSameAs(notes);
        assertThat(result.briefings()).isEqualTo(new McpPage<>(List.of(teaser), 0, 20, 1, 1));
    }

    @Test
    void theSearchListsTheBriefingsWithoutParticipants() {
        OffsetDateTime from = OffsetDateTime.parse("2027-01-01T00:00:00Z");
        BriefingFilter filter = new BriefingFilter(MISSION, null, from, null, true, false);
        when(query.search(HOME, filter, new PageRequest(0, 20), COMMANDER))
                .thenReturn(new Page<>(List.of(briefing), 0, 20, 1));

        McpPage<BriefingMcpDto> page = tools.briefingsSearch(null, MISSION, null, from, null, true, null, null, null);

        assertThat(page.content()).extracting(BriefingMcpDto::id).containsExactly(ID);
        assertThat(page.content().getFirst().participants()).isEmpty();
    }

    @Test
    void aBriefingIsShownWithItsParticipantsOrNotFound() {
        assertThat(tools.briefingGet(ID, null, null).mission()).isEqualTo(MISSION);
        assertThatThrownBy(() -> tools.briefingGet(ID, HOME, true)).isInstanceOf(BriefingNotFoundException.class);
    }

    @Test
    void aNewBriefingTakesItsMissionAndAnUpdateKeepsTheStoredOne() {
        BriefingMcpWriteDto body = new BriefingMcpWriteDto(HOME, MISSION, null, null, null, "Here", null, null,
                "SYN entry");
        BriefingMcpWriteDto other = new BriefingMcpWriteDto(HOME, UUID.randomUUID(), null, null, null, "There",
                null, null, "SYN entry");
        when(command.create(any(), eq("SYN entry"), eq(COMMANDER))).thenReturn(briefing);

        assertThat(tools.briefingCreate(body).id()).isEqualTo(ID);
        assertThat(tools.briefingUpdate(ID, other).id()).isEqualTo(ID);

        ArgumentCaptor<Briefing> created = ArgumentCaptor.forClass(Briefing.class);
        verify(command).create(created.capture(), eq("SYN entry"), eq(COMMANDER));
        assertThat(created.getValue().getMission()).isEqualTo(MISSION);
        ArgumentCaptor<Briefing> changed = ArgumentCaptor.forClass(Briefing.class);
        verify(command).update(eq(null), eq(ID), changed.capture(), eq("SYN entry"), eq(COMMANDER));
        assertThat(changed.getValue().getMission()).isEqualTo(MISSION);
        assertThat(changed.getValue().getLocation()).isEqualTo("There");
    }

    @Test
    void deleteAndRestoreUseTheCaller() {
        assertThat(tools.briefingDelete(ID, null, ID.toString())).isEqualTo(ID.toString());
        assertThat(tools.briefingRestore(ID, null).id()).isEqualTo(ID);

        verify(command).delete(null, ID, COMMANDER);
        verify(command).restore(null, ID, COMMANDER);
    }

    @Test
    void theRegistrationsAnswerTheIdOfTheBriefing() {
        String id = ID.toString();
        assertThat(tools.briefingRegister(ID, HOME, OPERATIVE)).isEqualTo(id);
        assertThat(tools.briefingUnregister(ID, HOME, OPERATIVE)).isEqualTo(id);
        assertThat(tools.briefingConfirm(ID, HOME, OPERATIVE, true, null)).isEqualTo(id);
        assertThat(tools.briefingDecline(ID, HOME, OPERATIVE)).isEqualTo(id);
        assertThat(tools.briefingAddOperative(ID, HOME, OPERATIVE, null)).isEqualTo(id);

        verify(command).register(HOME, ID, OPERATIVE, COMMANDER);
        verify(command).unregister(HOME, ID, OPERATIVE, COMMANDER);
        verify(command).confirm(HOME, ID, OPERATIVE, true, false, COMMANDER);
        verify(command).decline(HOME, ID, OPERATIVE, COMMANDER);
        verify(command).add(HOME, ID, OPERATIVE, false, COMMANDER);
    }

    @Test
    void theAddableOperativesComeFromTheOwnOrTheOtherFactions() {
        ApiContext context = mock(ApiContext.class);
        List<Operative> own = List.of(Operative.builder().id(OPERATIVE).build());
        List<Operative> foreign = List.of();
        List<OperativeSummaryDto> mapped = List.of();
        when(support.api(COMMANDER)).thenReturn(context);
        when(query.addableOperatives(ID, null, COMMANDER)).thenReturn(own);
        when(query.addableOperativesOfOtherFactions(ID, null, COMMANDER)).thenReturn(foreign);
        when(operatives.toSummaries(own, context)).thenReturn(mapped);
        when(operatives.toSummaries(foreign, context)).thenReturn(List.of(mock(OperativeSummaryDto.class)));

        assertThat(tools.briefingAddableOperatives(ID, null, null)).isSameAs(mapped);
        assertThat(tools.briefingAddableOperatives(ID, null, true)).hasSize(1);
    }

    @Test
    void theHandlersAreListedBlockedAndUnblocked() {
        UUID handler = UUID.randomUUID();
        List<HandlerEntry> blocked = List.of(new HandlerEntry(handler, "SYN", List.of()));
        List<HandlerEntry> blockable = List.of();
        BriefingHandlerBlocksDto dto = new BriefingHandlerBlocksDto(List.of(), List.of());
        when(blocks.blockedHandlers(null, ID, COMMANDER)).thenReturn(blocked);
        when(blocks.blockableHandlers(null, ID, COMMANDER)).thenReturn(blockable);
        when(blockMapper.toBlocks(blocked, blockable)).thenReturn(dto);

        assertThat(tools.briefingBlockedHandlers(ID, null)).isSameAs(dto);
        assertThat(tools.briefingBlockHandler(ID, null, handler, handler.toString())).isSameAs(dto);
        assertThat(tools.briefingUnblockHandler(ID, null, handler)).isSameAs(dto);
        verify(blockCommand).block(null, ID, handler, COMMANDER);
        verify(blockCommand).unblock(null, ID, handler, COMMANDER);
    }
}
