/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp;

import de.paladinsinn.torg.dcis.api.dto.ArbitrationConcludeDto;
import de.paladinsinn.torg.dcis.api.dto.ArbitrationDetailDto;
import de.paladinsinn.torg.dcis.api.dto.ArbitrationMayStartDto;
import de.paladinsinn.torg.dcis.api.dto.ArbitrationPageDto;
import de.paladinsinn.torg.dcis.api.dto.ArbitrationWriteDto;
import de.paladinsinn.torg.dcis.api.mapper.ArbitrationApiMapper;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationCommand;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationFilter;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationQuery;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationShown;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubjectType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The arbitration tools call the ports of the REST API with the caller of the request.
 */
class ArbitrationMcpToolsTest {
    private static final UUID ID = UUID.fromString("70000000-0000-4000-8000-000000000041");
    private static final UUID FIRST = UUID.fromString("70000000-0000-4000-8000-000000000042");
    private static final UUID SECOND = UUID.fromString("70000000-0000-4000-8000-000000000043");
    private static final OperativeCaller JUDGE = new OperativeCaller("judge", Set.of("JUDGE"), UUID.randomUUID());

    private final ArbitrationQuery query = mock(ArbitrationQuery.class);
    private final ArbitrationCommand command = mock(ArbitrationCommand.class);
    private final ArbitrationApiMapper mapper = mock(ArbitrationApiMapper.class);
    private final DcisMcpSupport support = mock(DcisMcpSupport.class);
    private final ArbitrationDetailDto detail = mock(ArbitrationDetailDto.class);
    private final Arbitration arbitration = Arbitration.builder().id(ID).name("SYN").build();

    private ArbitrationMcpTools tools;

    @BeforeEach
    void setUp() {
        when(support.caller()).thenReturn(JUDGE);
        when(mapper.toDetail(arbitration)).thenReturn(detail);
        when(query.findById(ID, false, JUDGE)).thenReturn(Optional.of(arbitration));
        tools = new ArbitrationMcpTools(query, command, mapper, support);
    }

    @Test
    void theArbitrationsAreSearchedAndShown() {
        Page<Arbitration> page = new Page<>(List.of(arbitration), 0, 20, 1);
        ArbitrationPageDto dto = mock(ArbitrationPageDto.class);
        when(query.search(new ArbitrationFilter(true, false), new PageRequest(0, 20), JUDGE)).thenReturn(page);
        when(mapper.toPage(page)).thenReturn(dto);

        assertThat(tools.arbitrationsSearch(true, null, null, null)).isSameAs(dto);
        assertThat(tools.arbitrationGet(ID, null)).isSameAs(detail);
        assertThatThrownBy(() -> tools.arbitrationGet(ID, true)).isInstanceOf(ArbitrationNotFoundException.class);
    }

    @Test
    void theSubjectTypeIsReadWithoutCase() {
        when(query.mayStart(new ArbitrationSubject(ArbitrationSubjectType.BLOCKLIST_ENTRY, ID, FIRST, SECOND), JUDGE))
                .thenReturn(true);

        assertThat(tools.arbitrationMayStart(" blocklist_entry ", ID, FIRST, SECOND))
                .isEqualTo(new ArbitrationMayStartDto(true));
    }

    @Test
    void theWritesUseTheCaller() {
        ArbitrationWriteDto body = new ArbitrationWriteDto("SYN", null, "Claim", List.of(), "SYN entry");
        ArbitrationConcludeDto conclusion = new ArbitrationConcludeDto("Judgment", null, "SYN entry");
        ArbitrationShown shown = mock(ArbitrationShown.class);
        when(mapper.toDraft(body)).thenReturn(arbitration);
        when(mapper.apply(body, arbitration)).thenReturn(arbitration);
        when(mapper.toShown(null)).thenReturn(shown);
        when(command.create(arbitration, "SYN entry", JUDGE)).thenReturn(arbitration);
        when(command.update(ID, arbitration, null, "SYN entry", JUDGE)).thenReturn(arbitration);
        when(command.conclude(ID, "Judgment", shown, "SYN entry", JUDGE)).thenReturn(arbitration);
        when(command.assignJudge(ID, FIRST, SECOND, JUDGE)).thenReturn(arbitration);
        when(command.addBlock(ID, FIRST, SECOND, JUDGE)).thenReturn(arbitration);
        when(command.removeBlock(ID, FIRST, SECOND, JUDGE)).thenReturn(arbitration);
        when(command.restore(ID, JUDGE)).thenReturn(arbitration);

        assertThat(tools.arbitrationCreate(body)).isSameAs(detail);
        assertThat(tools.arbitrationUpdate(ID, body)).isSameAs(detail);
        assertThat(tools.arbitrationConclude(ID, conclusion)).isSameAs(detail);
        assertThat(tools.arbitrationAssignJudge(ID, FIRST, SECOND)).isSameAs(detail);
        assertThat(tools.arbitrationBlockAdd(ID, FIRST, SECOND)).isSameAs(detail);
        assertThat(tools.arbitrationBlockRemove(ID, FIRST, SECOND)).isSameAs(detail);
        assertThat(tools.arbitrationDelete(ID, ID.toString())).isEqualTo(ID.toString());
        assertThat(tools.arbitrationRestore(ID)).isSameAs(detail);
        verify(command).delete(ID, JUDGE);
    }
}
