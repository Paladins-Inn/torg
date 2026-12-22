/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.FactionQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.ui.ConcurrentModel;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * A user profile the viewer may not see answers 404 on every page and sub-resource; a change the viewer may not make on
 * a visible profile stays 403.
 */
class UserProfilePagesHiddenTest {
    private static final UUID ID = UUID.fromString("90000000-0000-4000-8000-0000000000e1");

    private final UserProfileQuery query = mock(UserProfileQuery.class);
    private final UserProfileCommand command = mock(UserProfileCommand.class);
    private final UserProfilePagesController controller = new UserProfilePagesController(query, command,
            new OperativeCallerFactory(), mock(FactionSelection.class), mock(DcisViewMapper.class),
            mock(UserProfileViewMapper.class), mock(FactionQuery.class), mock(FactionViewMapper.class));
    private final TestingAuthenticationToken other = new TestingAuthenticationToken("syn-other", "n/a", "ROLE_HANDLER");
    private final MockHttpServletRequest request = new MockHttpServletRequest();

    @Test
    void everyPageOfAHiddenProfileAnswersNotFound() {
        when(query.get(eq(ID), any(OperativeCaller.class))).thenThrow(new OperativeAccessDeniedException("x", ID));

        assertThatThrownBy(() -> controller.detail(ID, null, other, request, new ConcurrentModel()))
                .isInstanceOf(UserProfileNotFoundException.class);
        assertThatThrownBy(() -> controller.editForm(ID, other, request, new ConcurrentModel()))
                .isInstanceOf(UserProfileNotFoundException.class);
        assertThatThrownBy(() -> controller.delete(ID, other, request))
                .isInstanceOf(UserProfileNotFoundException.class);
        assertThatThrownBy(() -> controller.restore(ID, other, request))
                .isInstanceOf(UserProfileNotFoundException.class);
        assertThatThrownBy(() -> controller.reloadRoles(ID, other, request))
                .isInstanceOf(UserProfileNotFoundException.class);
        assertThatThrownBy(() -> controller.changeRoles(ID, List.of(), 1, null, other, request,
                new MockHttpServletResponse(), new ConcurrentModel())).isInstanceOf(UserProfileNotFoundException.class);
        assertThatThrownBy(() -> controller.changeCommanderFactions(ID, List.of(), 1, other, request,
                new MockHttpServletResponse(), new ConcurrentModel())).isInstanceOf(UserProfileNotFoundException.class);
        verifyNoInteractions(command);
    }

    @Test
    void aForbiddenChangeOfAVisibleProfileStaysForbidden() {
        when(query.get(eq(ID), any(OperativeCaller.class))).thenReturn(UserProfile.builder().id(ID).build());
        doThrow(new OperativeAccessDeniedException("x", ID)).when(command).delete(eq(ID), any(OperativeCaller.class));

        assertThatThrownBy(() -> controller.delete(ID, other, request))
                .isInstanceOf(OperativeAccessDeniedException.class);
        // The edit form of a visible profile that the viewer does not manage is forbidden as well.
        assertThatThrownBy(() -> controller.editForm(ID, other, request, new ConcurrentModel()))
                .isInstanceOf(OperativeAccessDeniedException.class);
    }
}
