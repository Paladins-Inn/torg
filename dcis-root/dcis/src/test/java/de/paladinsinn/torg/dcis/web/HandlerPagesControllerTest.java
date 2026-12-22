/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.OperativeTilesView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.Authentication;
import org.springframework.ui.ConcurrentModel;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The Handler tab of the user profile: the operatives of the profile in the selected faction.
 */
class HandlerPagesControllerTest {
    private static final UUID ID = UUID.fromString("90000000-0000-4000-8000-000000000001");

    private final UserProfileQuery profiles = mock(UserProfileQuery.class);
    private final OperativeQuery operatives = mock(OperativeQuery.class);
    private final OperativeCallerFactory callers = mock(OperativeCallerFactory.class);
    private final FactionSelection selection = mock(FactionSelection.class);
    private final DcisViewMapper views = mock(DcisViewMapper.class);
    private final HandlerPagesController controller =
            new HandlerPagesController(profiles, operatives, callers, selection, views);
    private final Authentication auth = mock(Authentication.class);
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final ConcurrentModel model = new ConcurrentModel();
    private final Frame frame = new Frame(null, "/ctx", "f", null, List.of(), List.of(), true, false, "alice", null,
            "/user-profile", List.of());
    private final OperativeCaller caller = new OperativeCaller("alice", Set.of("HANDLER"));

    @BeforeEach
    void setUp() {
        when(callers.from(auth)).thenReturn(caller);
        when(selection.current(request)).thenReturn("f");
        when(views.frame(any(), any(), any())).thenReturn(frame);
    }

    @Test
    void theOperativesOfTheProfileInTheSelectedFactionShowAsFragment() {
        Page<Operative> found = new Page<>(List.of(), 1, DcisViewMapper.PAGE_SIZE, 0);
        OperativeTilesView tiles = mock(OperativeTilesView.class);
        when(operatives.findByOwner("f", ID, new PageRequest(1, DcisViewMapper.PAGE_SIZE))).thenReturn(found);
        when(views.handlerOperatives(frame, "/ctx/user-profile/" + ID + "/operatives", found)).thenReturn(tiles);

        String view = controller.ofHandler(ID, 2, auth, request, model);

        assertThat(view).isEqualTo("dcis/fragments/handlerOperatives");
        assertThat(model.getAttribute("view")).isSameAs(tiles);
    }

    @Test
    void aProfileTheViewerCannotSeeListsNothing() {
        when(profiles.get(ID, caller)).thenThrow(new UserProfileNotFoundException(ID));

        assertThatThrownBy(() -> controller.ofHandler(ID, 1, auth, request, model))
                .isInstanceOf(UserProfileNotFoundException.class);
        verifyNoInteractions(operatives);
        assertThat(model.getAttribute("view")).isNull();
    }
}
