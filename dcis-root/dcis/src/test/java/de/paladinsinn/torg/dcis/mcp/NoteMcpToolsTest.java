/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesCommand;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesFilter;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.mcp.dto.NoteMcpWriteDto;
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
 * The note tools call the ports of the pages with the caller of the request and show the internal note only to the
 * managers.
 */
class NoteMcpToolsTest {
    private static final UUID ID = UUID.fromString("70000000-0000-4000-8000-0000000000a1");
    private static final String HOME = "delphi-council";
    private static final OperativeCaller ORGA = new OperativeCaller("orga", Set.of("ORGA"), UUID.randomUUID());
    private static final OperativeCaller HANDLER = new OperativeCaller("handler", Set.of("HANDLER"),
            UUID.randomUUID());

    private final NoteToOperativesQuery query = mock(NoteToOperativesQuery.class);
    private final NoteToOperativesCommand command = mock(NoteToOperativesCommand.class);
    private final DcisMcpSupport support = mock(DcisMcpSupport.class);
    private final Factions factions = mock(Factions.class);
    private final NoteToOperatives note = NoteToOperatives.builder().id(ID).version(1).name("SYN")
            .internalNote("Secret").build();

    private NoteMcpTools tools;

    @BeforeEach
    void setUp() {
        when(support.caller()).thenReturn(ORGA);
        when(support.getFactions()).thenReturn(factions);
        when(support.getContextPath()).thenReturn("");
        when(factions.resolve(any())).thenReturn(HOME);
        when(query.findByIdForRequest(eq(ID), any(), eq(false), any())).thenReturn(Optional.of(note));
        tools = new NoteMcpTools(query, command, new DcisMcpMapperImpl(), support);
    }

    @Test
    void theInternalNoteIsOnlyShownToManagers() {
        when(query.search(eq(HOME), eq(new NoteToOperativesFilter("SYN", false)), eq(new PageRequest(0, 20)), any()))
                .thenReturn(new Page<>(List.of(note), 0, 20, 1));

        assertThat(tools.notesSearch(null, "SYN", null, null, null).content().getFirst().internalNote())
                .isEqualTo("Secret");
        assertThat(tools.noteGet(ID, null, null).internalNote()).isEqualTo("Secret");

        when(support.caller()).thenReturn(HANDLER);
        assertThat(tools.notesSearch(null, "SYN", null, null, null).content().getFirst().internalNote()).isNull();
        assertThat(tools.noteGet(ID, null, false).internalNote()).isNull();
        assertThatThrownBy(() -> tools.noteGet(ID, null, true))
                .isInstanceOf(NoteToOperativesNotFoundException.class);
    }

    @Test
    void theWritesUseTheCaller() {
        NoteMcpWriteDto body = new NoteMcpWriteDto("SYN", List.of(HOME), null, null, null, null, null, null, null,
                "SYN entry");
        when(query.newNote(HOME)).thenReturn(NoteToOperatives.builder().build());
        when(command.create(any(), eq("SYN entry"), eq(ORGA))).thenReturn(note);
        when(command.update(eq(null), eq(ID), any(), eq(null), eq("SYN entry"), eq(ORGA))).thenReturn(note);
        when(command.assignFactions(null, ID, Set.of(HOME), ORGA)).thenReturn(note);
        when(command.assignFactions(null, ID, Set.of(), ORGA)).thenReturn(note);
        when(command.restore(null, ID, ORGA)).thenReturn(note);

        assertThat(tools.noteCreate(null, body).internalNote()).isEqualTo("Secret");
        assertThat(tools.noteUpdate(ID, null, body).id()).isEqualTo(ID);
        assertThat(tools.noteAssignFactions(ID, null, List.of(HOME)).id()).isEqualTo(ID);
        assertThat(tools.noteAssignFactions(ID, null, null).id()).isEqualTo(ID);
        assertThat(tools.noteDelete(ID, null, ID.toString())).isEqualTo(ID.toString());
        assertThat(tools.noteRestore(ID, null).id()).isEqualTo(ID);
        verify(command).delete(null, ID, ORGA);
    }
}
