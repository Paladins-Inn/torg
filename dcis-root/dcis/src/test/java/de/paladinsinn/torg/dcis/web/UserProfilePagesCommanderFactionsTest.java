/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.FactionQuery;
import de.paladinsinn.torg.dcis.application.port.in.InvalidUserProfileException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.web.model.CommanderFactionsView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.UserProfileDetailView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.ui.ConcurrentModel;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The commander factions on the user profile page (ADR-056): the form target and the detail page with the choice.
 */
class UserProfilePagesCommanderFactionsTest {
    private static final UUID ID = UUID.fromString("90000000-0000-4000-8000-0000000000c1");

    private final UserProfileQuery query = mock(UserProfileQuery.class);
    private final UserProfileCommand command = mock(UserProfileCommand.class);
    private final FactionSelection selection = mock(FactionSelection.class);
    private final DcisViewMapper views = mock(DcisViewMapper.class);
    private final UserProfileViewMapper profiles = mock(UserProfileViewMapper.class);
    private final FactionQuery factionQuery = mock(FactionQuery.class);
    private final FactionViewMapper factionViews = mock(FactionViewMapper.class);
    private final UserProfilePagesController controller = new UserProfilePagesController(query, command,
            new OperativeCallerFactory(), selection, views, profiles, factionQuery, factionViews);
    private final TestingAuthenticationToken owner = new TestingAuthenticationToken("syn-owner", "n/a", "ROLE_HANDLER");
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final Frame frame = new Frame(null, "/ctx", "f", null, List.of(), List.of(), true, false, "syn-owner",
            null, "/user-profile", List.of());

    private UserProfile profile(final UserRole... roles) {
        OffsetDateTime now = OffsetDateTime.parse("2026-12-22T10:00:00Z");
        return UserProfile.builder().id(ID).version(2).issuer("https://sso.test.invalid/realms/syn").subject("sub")
                .userName("syn-owner").name("SYN Owner").roles(Set.of(roles)).commanderFactions(Set.of("syn-alpha"))
                .created(now).modified(now).build();
    }

    @BeforeEach
    void setUp() {
        when(views.frame(any(), any(), any())).thenReturn(frame);
    }

    @Test
    void theChosenFactionsAreSentToTheUseCaseAndTheTabIsShownAgain() {
        String view = controller.changeCommanderFactions(ID, List.of("syn-alpha", "syn-beta"), 2, owner, request,
                new MockHttpServletResponse(), new ConcurrentModel());

        // The form sits on the Missions tab, which ?tab=briefings opens again.
        assertThat(view).isEqualTo("redirect:/user-profile/" + ID + "?tab=briefings");
        verify(command).updateCommanderFactions(eq(ID), eq(Set.of("syn-alpha", "syn-beta")), eq(2),
                any(OperativeCaller.class));
    }

    @Test
    void noCheckedFactionClearsTheChoice() {
        controller.changeCommanderFactions(ID, null, 2, owner, request, new MockHttpServletResponse(),
                new ConcurrentModel());

        verify(command).updateCommanderFactions(eq(ID), eq(Set.of()), eq(2), any(OperativeCaller.class));
    }

    @Test
    void aRejectedChoiceShowsTheDetailPageWithTheErrors() {
        InvalidUserProfileException invalid = new InvalidUserProfileException(
                List.of(Violation.of("commanderFactions", "violation.commander-role-required")));
        doThrow(invalid).when(command).updateCommanderFactions(eq(ID), any(), any(), any(OperativeCaller.class));
        UserProfile stored = profile(UserRole.HANDLER);
        when(query.get(eq(ID), any(OperativeCaller.class))).thenReturn(stored);
        UserProfileDetailView detail = mock(UserProfileDetailView.class);
        when(profiles.errors(invalid)).thenReturn(List.of("not a commander"));
        when(profiles.detail(eq(frame), eq(stored), any(), any(), any(), any(), eq("briefings"), any(),
                eq(List.of("not a commander")))).thenReturn(detail);
        MockHttpServletResponse response = new MockHttpServletResponse();
        ConcurrentModel model = new ConcurrentModel();

        String view = controller.changeCommanderFactions(ID, List.of("syn-alpha"), 2, owner, request, response, model);

        assertThat(view).isEqualTo("dcis/pages/userProfileDetail");
        assertThat(response.getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT.value());
        assertThat(model.getAttribute("view")).isSameAs(detail);
    }

    @Test
    void theDetailPageOfACommanderCarriesTheChoiceOfFactionsForASignedInViewer() {
        UserProfile stored = profile(UserRole.COMMANDER);
        Faction faction = Faction.builder().id(UUID.randomUUID()).slug("syn-alpha").name("SYN Alpha").build();
        when(query.get(eq(ID), any(OperativeCaller.class))).thenReturn(stored);
        when(factionQuery.list(any())).thenReturn(new Page<>(List.of(faction), 0, 100, 1));
        CommanderFactionsView choice = new CommanderFactionsView(false, "/x", 2, List.of());
        when(factionViews.commanderFactions(eq(List.of(faction)), eq(Set.of("syn-alpha")), eq(false),
                eq("/ctx/user-profile/" + ID + "/commander-factions"), eq(2))).thenReturn(choice);
        UserProfileDetailView detail = mock(UserProfileDetailView.class);
        when(profiles.detail(eq(frame), eq(stored), any(), any(), any(), any(), eq("commander"), eq(choice), any()))
                .thenReturn(detail);
        ConcurrentModel model = new ConcurrentModel();

        assertThat(controller.detail(ID, "commander", owner, request, model)).isEqualTo("dcis/pages/userProfileDetail");
        assertThat(model.getAttribute("view")).isSameAs(detail);
    }

    @Test
    void theDetailPageOfAnAnonymousViewerOrANonCommanderHasNoChoice() {
        UserProfile plain = profile(UserRole.HANDLER);
        when(query.get(eq(ID), any(OperativeCaller.class))).thenReturn(plain);
        UserProfileDetailView detail = mock(UserProfileDetailView.class);
        when(profiles.detail(eq(frame), eq(plain), any(), any(), any(), any(), eq(null), eq(null), any()))
                .thenReturn(detail);
        ConcurrentModel model = new ConcurrentModel();

        controller.detail(ID, null, owner, request, model);
        assertThat(model.getAttribute("view")).isSameAs(detail);

        UserProfile commander = profile(UserRole.COMMANDER);
        when(query.get(eq(ID), any(OperativeCaller.class))).thenReturn(commander);
        when(profiles.detail(eq(frame), eq(commander), any(), any(), any(), any(), eq(null), eq(null), any()))
                .thenReturn(detail);
        controller.detail(ID, null, null, request, model);
        assertThat(model.getAttribute("view")).isSameAs(detail);
    }
}
