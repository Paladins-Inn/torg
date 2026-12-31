/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.api.dto.NewsConsentDeclarationDto;
import de.paladinsinn.torg.dcis.api.dto.NewsConsentDto;
import de.paladinsinn.torg.dcis.api.dto.NewsConsentEvidencePageDto;
import de.paladinsinn.torg.dcis.api.dto.NewsConsentRepetitionDto;
import de.paladinsinn.torg.dcis.api.mapper.NewsConsentApiMapper;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentCommand;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentEvidenceCommand;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentEvidenceFilter;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentEvidenceQuery;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentGrant;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentQuery;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentRepeatCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.domain.model.NewsConsentDeclaration;
import de.paladinsinn.torg.dcis.domain.model.NewsConsentEvidence;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The tools of the news consents call the ports of the REST API with the caller of the request.
 */
class NewsConsentMcpToolsTest {
    private static final UUID ID = UUID.fromString("70000000-0000-4000-8000-000000000021");
    private static final UUID OWNER = UUID.fromString("70000000-0000-4000-8000-000000000022");
    private static final String HOME = "delphi-council";
    private static final OperativeCaller HANDLER = new OperativeCaller("handler", Set.of("HANDLER"), OWNER);

    private final OperativeQuery operatives = mock(OperativeQuery.class);
    private final NewsConsentQuery query = mock(NewsConsentQuery.class);
    private final NewsConsentCommand command = mock(NewsConsentCommand.class);
    private final NewsConsentEvidenceQuery evidences = mock(NewsConsentEvidenceQuery.class);
    private final NewsConsentEvidenceCommand evidenceCommand = mock(NewsConsentEvidenceCommand.class);
    private final NewsConsentRepeatCommand repeats = mock(NewsConsentRepeatCommand.class);
    private final NewsConsentApiMapper mapper = mock(NewsConsentApiMapper.class);
    private final DcisMcpSupport support = mock(DcisMcpSupport.class);
    private final MessageLocalizer t = mock(MessageLocalizer.class);
    private final Operative operative = Operative.builder().id(ID).faction(HOME).owner(OWNER).build();
    private final NewsConsentDeclaration declaration = new NewsConsentDeclaration("1", "en", List.of("SYN"));

    private NewsConsentMcpTools tools;

    @BeforeEach
    void setUp() {
        when(support.caller()).thenReturn(HANDLER);
        when(support.getLocalizer()).thenReturn(t);
        when(t.locale()).thenReturn(Locale.ENGLISH);
        when(operatives.findByIdForRequest(ID, null)).thenReturn(Optional.of(operative));
        tools = new NewsConsentMcpTools(operatives, query, command, evidences, evidenceCommand, repeats, mapper,
                support);
    }

    @Test
    void theDeclarationIsEnglishByDefault() {
        NewsConsentDeclarationDto dto = mock(NewsConsentDeclarationDto.class);
        when(query.presentDeclaration("en")).thenReturn(declaration);
        when(query.presentDeclaration("de")).thenReturn(declaration);
        when(mapper.toDeclaration(declaration)).thenReturn(dto);

        assertThat(tools.newsConsentDeclaration(null)).isSameAs(dto);
        assertThat(tools.newsConsentDeclaration("de")).isSameAs(dto);
    }

    @Test
    void theOwnerSeesTheConsentAndOthersAreRefused() {
        NewsConsentDto dto = mock(NewsConsentDto.class);
        when(query.presentDeclaration("en")).thenReturn(declaration);
        when(mapper.toConsent(operative, declaration)).thenReturn(dto);

        assertThat(tools.newsConsentGet(ID, null)).isSameAs(dto);

        when(support.caller()).thenReturn(new OperativeCaller("other", Set.of("HANDLER"), UUID.randomUUID()));
        assertThatThrownBy(() -> tools.newsConsentGet(ID, null)).isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> tools.newsConsentGet(UUID.randomUUID(), null))
                .isInstanceOf(OperativeNotFoundException.class);
    }

    @Test
    void theConsentIsGrantedAndWithdrawn() {
        assertThat(tools.newsConsentGrant(ID, null, "1", "en", true)).isEqualTo(ID.toString());
        assertThat(tools.newsConsentWithdraw(ID, null, null)).isEqualTo(ID.toString());
        assertThat(tools.newsConsentWithdraw(ID, null, true)).isEqualTo(ID.toString());

        verify(command).grant(HOME, ID, new NewsConsentGrant("1", "en", true), HANDLER);
        verify(command).withdraw(HOME, ID, false, HANDLER);
        verify(command).withdraw(HOME, ID, true, HANDLER);
    }

    @Test
    void theEvidencesAreListedHeldAndRepeated() {
        Page<NewsConsentEvidence> page = new Page<>(List.of(), 0, 20, 0);
        NewsConsentEvidencePageDto dto = mock(NewsConsentEvidencePageDto.class);
        when(evidences.find(new NewsConsentEvidenceFilter(ID, null), new PageRequest(0, 20), HANDLER)).thenReturn(page);
        when(mapper.toPage(page)).thenReturn(dto);
        when(repeats.repeatAll(HANDLER)).thenReturn(4);

        assertThat(tools.newsConsentEvidences(ID, null, null, null)).isSameAs(dto);
        assertThat(tools.newsConsentEvidenceHold(ID, true)).isEqualTo(ID.toString());
        assertThat(tools.newsConsentRepeatAll()).isEqualTo(new NewsConsentRepetitionDto(4));
        verify(evidenceCommand).setHold(ID, true, HANDLER);
    }
}
