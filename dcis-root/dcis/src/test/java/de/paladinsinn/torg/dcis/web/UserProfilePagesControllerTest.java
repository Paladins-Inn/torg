/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.InvalidUserProfileException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.FactionQuery;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserProfilePolicy;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.servlet.View;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The successful role changes of the user profile pages (ADR-056). The integration tests have no Keycloak admin
 * client, so they reach only the failures; here the use cases are stubs.
 */
class UserProfilePagesControllerTest {
    private final UserProfileCommand command = mock(UserProfileCommand.class);
    private final UserProfileQuery query = mock(UserProfileQuery.class);
    private final UserProfilePagesController controller = new UserProfilePagesController(
            query, command, new OperativeCallerFactory(), mock(FactionSelection.class),
            mock(DcisViewMapper.class), mock(UserProfileViewMapper.class), mock(FactionQuery.class),
            mock(FactionViewMapper.class));
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-22T10:00:00Z"), ZoneOffset.UTC);
    private final TestingAuthenticationToken admin = new TestingAuthenticationToken("syn-admin", "n/a", "ROLE_ADMIN");

    private UUID stored(final UserRole... roles) {
        UserProfile profile = UserProfile.newFor("https://sso.example.invalid/realms/syn", "sub-syn-target",
                "syn-target", "SYN Target", null, Set.of(roles), CLOCK);
        when(query.get(eq(profile.getId()), any())).thenReturn(profile);
        return profile.getId();
    }

    @Test
    void aSuccessfulRoleChangeLeadsBackToTheProfile() {
        UUID id = stored(UserRole.COMMANDER);
        MockHttpServletRequest request = new MockHttpServletRequest();

        String view = controller.changeRoles(id, List.of("HANDLER", "judge", "nonsense"), 3, null, admin, request,
                new MockHttpServletResponse(), new ExtendedModelMap());

        assertThat(view).isEqualTo("redirect:/user-profile/" + id);
        assertThat(request.getAttribute(View.RESPONSE_STATUS_ATTRIBUTE)).isEqualTo(HttpStatus.SEE_OTHER);
        verify(command).changeRoles(eq(id), eq(EnumSet.of(UserRole.HANDLER, UserRole.JUDGE)), eq(3), eq(null),
                any(OperativeCaller.class));
    }

    @Test
    void anOrgaSetsOnlyTheRoleJudgeAndTheOtherRolesOfTheProfileStay() {
        UUID id = stored(UserRole.HANDLER, UserRole.COMMANDER, UserRole.ORGA);
        TestingAuthenticationToken orga = new TestingAuthenticationToken("syn-orga", "n/a", "ROLE_ORGA");

        controller.changeRoles(id, List.of("JUDGE"), 3, null, orga, new MockHttpServletRequest(),
                new MockHttpServletResponse(), new ExtendedModelMap());
        // A sent role without a box reaches the use case, which refuses it (strict).
        controller.changeRoles(id, List.of("JUDGE", "ADMIN"), 3, null, orga, new MockHttpServletRequest(),
                new MockHttpServletResponse(), new ExtendedModelMap());

        verify(command).changeRoles(eq(id),
                eq(EnumSet.of(UserRole.HANDLER, UserRole.COMMANDER, UserRole.ORGA, UserRole.JUDGE)), eq(3), eq(null),
                any(OperativeCaller.class));
        verify(command).changeRoles(eq(id), eq(EnumSet.of(UserRole.HANDLER, UserRole.COMMANDER, UserRole.ORGA,
                UserRole.JUDGE, UserRole.ADMIN)), eq(3), eq(null), any(OperativeCaller.class));
    }

    @Test
    void theSelfServiceAndTheResignationLeadBackToTheProfile() {
        UUID id = stored(UserRole.JUDGE);
        MockHttpServletRequest request = new MockHttpServletRequest();

        assertThat(controller.changeOwnRoles(id, List.of("HANDLER", "commander", "nonsense"), 4, admin, request,
                new MockHttpServletResponse(), new ExtendedModelMap())).isEqualTo("redirect:/user-profile/" + id);
        assertThat(controller.changeOwnRoles(id, null, 4, admin, request, new MockHttpServletResponse(),
                new ExtendedModelMap())).isEqualTo("redirect:/user-profile/" + id);
        assertThat(controller.resign(id, "judge", 5, admin, request, new MockHttpServletResponse(),
                new ExtendedModelMap())).isEqualTo("redirect:/user-profile/" + id);

        verify(command).changeOwnRoles(eq(id), eq(EnumSet.of(UserRole.HANDLER, UserRole.COMMANDER)), eq(4),
                any(OperativeCaller.class));
        verify(command).changeOwnRoles(eq(id), eq(EnumSet.noneOf(UserRole.class)), eq(4), any(OperativeCaller.class));
        verify(command).resign(eq(id), eq(UserRole.JUDGE), eq(5), any(OperativeCaller.class));
    }

    @Test
    void aRejectedSelfServiceOrResignationShowsTheProfileWithTheErrors() {
        UUID id = stored(UserRole.JUDGE);
        InvalidUserProfileException invalid = new InvalidUserProfileException(
                List.of(Violation.of("role", UserProfilePolicy.ROLE_NOT_HELD, "ORGA")));
        when(command.changeOwnRoles(any(), any(), any(), any())).thenThrow(invalid);
        when(command.resign(any(), any(), any(), any())).thenThrow(invalid);
        MockHttpServletResponse ownRoles = new MockHttpServletResponse();
        MockHttpServletResponse resign = new MockHttpServletResponse();

        assertThat(controller.changeOwnRoles(id, List.of(), 4, admin, new MockHttpServletRequest(), ownRoles,
                new ExtendedModelMap())).isEqualTo("dcis/pages/userProfileDetail");
        assertThat(controller.resign(id, null, 4, admin, new MockHttpServletRequest(), resign,
                new ExtendedModelMap())).isEqualTo("dcis/pages/userProfileDetail");
        assertThat(ownRoles.getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT.value());
        assertThat(resign.getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT.value());
        verify(command).resign(eq(id), eq(null), eq(4), any(OperativeCaller.class));
    }

    @Test
    void aSuccessfulReloadLeadsBackToTheProfile() {
        UUID id = UUID.randomUUID();

        assertThat(controller.reloadRoles(id, admin, new MockHttpServletRequest()))
                .isEqualTo("redirect:/user-profile/" + id);
        verify(command).reloadRoles(eq(id), any(OperativeCaller.class));
    }
}
