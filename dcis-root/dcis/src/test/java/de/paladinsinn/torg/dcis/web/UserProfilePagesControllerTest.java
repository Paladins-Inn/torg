/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.FactionQuery;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.servlet.View;

import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * The successful role changes of the user profile pages (ADR-056). The integration tests have no Keycloak admin
 * client, so they reach only the failures; here the use cases are stubs.
 */
class UserProfilePagesControllerTest {
    private final UserProfileCommand command = mock(UserProfileCommand.class);
    private final UserProfilePagesController controller = new UserProfilePagesController(
            mock(UserProfileQuery.class), command, new OperativeCallerFactory(), mock(FactionSelection.class),
            mock(DcisViewMapper.class), mock(UserProfileViewMapper.class), mock(FactionQuery.class),
            mock(FactionViewMapper.class));
    private final TestingAuthenticationToken admin = new TestingAuthenticationToken("syn-admin", "n/a", "ROLE_ADMIN");

    @Test
    void aSuccessfulRoleChangeLeadsBackToTheProfile() {
        UUID id = UUID.randomUUID();
        MockHttpServletRequest request = new MockHttpServletRequest();

        String view = controller.changeRoles(id, List.of("HANDLER", "judge", "nonsense"), 3, null, admin, request,
                new MockHttpServletResponse(), new ExtendedModelMap());

        assertThat(view).isEqualTo("redirect:/user-profile/" + id);
        assertThat(request.getAttribute(View.RESPONSE_STATUS_ATTRIBUTE)).isEqualTo(HttpStatus.SEE_OTHER);
        verify(command).changeRoles(eq(id), eq(EnumSet.of(UserRole.HANDLER, UserRole.JUDGE)), eq(3), eq(null),
                any(OperativeCaller.class));
    }

    @Test
    void aSuccessfulReloadLeadsBackToTheProfile() {
        UUID id = UUID.randomUUID();

        assertThat(controller.reloadRoles(id, admin, new MockHttpServletRequest()))
                .isEqualTo("redirect:/user-profile/" + id);
        verify(command).reloadRoles(eq(id), any(OperativeCaller.class));
    }
}
