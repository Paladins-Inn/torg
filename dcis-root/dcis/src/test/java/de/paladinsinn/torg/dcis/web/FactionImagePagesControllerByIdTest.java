/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.FactionImageCommand;
import de.paladinsinn.torg.dcis.application.port.in.FactionNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.FactionQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.ui.ConcurrentModel;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The form of the faction images addressed by the id of the faction (ADR-042): an unknown faction is not found, and a
 * saved form hands the changes to the use case and leads to the faction.
 */
class FactionImagePagesControllerByIdTest {
    private static final UUID ID = UUID.fromString("00000000-0000-4000-8000-00000000f0c1");

    private final FactionQuery query = mock(FactionQuery.class);
    private final FactionImageCommand command = mock(FactionImageCommand.class);
    private final OperativeCallerFactory callers = mock(OperativeCallerFactory.class);
    private final Authentication auth = mock(Authentication.class);
    private final FactionImagePagesController controller = new FactionImagePagesController(query, command, callers,
            mock(FactionSelection.class), mock(DcisViewMapper.class), mock(FactionViewMapper.class),
            mock(FactionImageViewMapper.class), mock(ImageFields.class));

    @Test
    void anUnknownFactionIsNotFound() {
        when(callers.from(auth)).thenReturn(OperativeCaller.anonymous());
        when(query.findById(ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.save(ID, Map.of(), null, null, null, auth, new MockHttpServletRequest(),
                new MockHttpServletResponse(), new ConcurrentModel())).isInstanceOf(FactionNotFoundException.class);
    }

    @Test
    void aSavedFormChangesTheImagesAndLeadsToTheFaction() {
        OperativeCaller caller = OperativeCaller.anonymous();
        Faction faction = Faction.builder().id(ID).slug("syn-faction").name("SYN").cosm("core-earth").build();
        when(callers.from(auth)).thenReturn(caller);
        when(query.findById(ID)).thenReturn(Optional.of(faction));
        when(command.changeImages(eq(ID), any(), eq("SYN entry"), eq(caller))).thenReturn(faction);
        MockHttpServletRequest request = new MockHttpServletRequest();

        String view = controller.save(ID, Map.of("historyEntry", "SYN entry"), null, null, null, auth, request,
                new MockHttpServletResponse(), new ConcurrentModel());

        assertThat(view).isEqualTo("redirect:/factions/syn-faction");
        verify(command).changeImages(eq(ID), any(List.class), eq("SYN entry"), eq(caller));
    }
}
