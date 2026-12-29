/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import de.paladinsinn.torg.dcis.api.security.SharedProfileAuthorities;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationCommand;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationFilter;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationJudgeConflictException;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationQuery;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationShown;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationSubjectNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidArbitrationException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileFilter;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationParty;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationPartyRole;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.web.model.ArbitrationFormInput;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.servlet.View;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The arbitration pages with stubbed use cases (ADR-060): the redirects with their toasts, the rejected forms with
 * status 422, the conflicts, and the answers for unknown subjects and arbitrations. The view mapper is real, so the
 * models reach the templates as they are rendered.
 */
class ArbitrationPagesControllerTest {
    private static final UUID ID = UUID.fromString("a4d00000-0000-4000-8000-000000000011");
    private static final UUID PROFILE = UUID.fromString("a4d00000-0000-4000-8000-0000000000f1");
    private static final String CLAIM = "SYN claim";
    private static final Set<UUID> PARTIES = Set.of(PROFILE);
    private static final UUID JUDGE = UUID.fromString("a4d00000-0000-4000-8000-0000000000f2");
    private static final UUID SUBJECT = UUID.fromString("a4d00000-0000-4000-8000-0000000000f3");

    private final ArbitrationQuery query = mock(ArbitrationQuery.class);
    private final ArbitrationCommand command = mock(ArbitrationCommand.class);
    private final UserProfileQuery profiles = mock(UserProfileQuery.class);
    private final ArbitrationViewMapper mapper = mock(ArbitrationViewMapper.class);
    private final ArbitrationPagesController controller = new ArbitrationPagesController(query, command, profiles,
            new OperativeCallerFactory(SharedProfileAuthorities::profileIdOf), mock(FactionSelection.class), mock(DcisViewMapper.class), mapper);

    private static TestingAuthenticationToken as(final String... roles) {
        List<org.springframework.security.core.GrantedAuthority> authorities = new java.util.ArrayList<>();
        for (String role : roles) {
            authorities.add(new SimpleGrantedAuthority("ROLE_" + role));
        }
        authorities.add(new UserProfileAuthority(PROFILE));
        TestingAuthenticationToken token = new TestingAuthenticationToken("syn-user", "n/a", authorities);
        token.setAuthenticated(true);
        return token;
    }

    private static Arbitration stored() {
        OffsetDateTime now = OffsetDateTime.now(Clock.systemUTC());
        return Arbitration.builder().id(ID).version(4).created(now).modified(now).name("SYN")
                .subject(ArbitrationSubject.debrief(SUBJECT)).claim("Claim").judge(JUDGE).startedBy(PROFILE)
                .party(ArbitrationParty.of(PROFILE, ArbitrationPartyRole.CLAIMANT)).build();
    }

    private static ArbitrationFormInput startInput(final String type, final String subject) {
        return new ArbitrationFormInput(null, "Name", "Claim", null, type, subject, null, null, null, null, null,
                null);
    }

    private static ArbitrationFormInput editInput() {
        return new ArbitrationFormInput(null, "Name", "Claim", "Entry", null, null, null, null,
                List.of(PROFILE.toString()), List.of("CLAIMANT"), null, null);
    }

    private static InvalidArbitrationException invalid() {
        return new InvalidArbitrationException(List.of(Violation.of("name", Violation.REQUIRED)));
    }

    private static ConcurrentChangeException changed() {
        return new ConcurrentChangeException(HistoryOwnerType.ARBITRATION, ID, 4, 5);
    }

    private void found() {
        when(query.findById(eq(ID), anyBoolean(), any())).thenReturn(Optional.of(stored()));
    }

    @Test
    void theListAnswersTheFragmentForHtmxAndThePageOtherwise() {
        when(query.search(any(), any(), any())).thenReturn(new Page<>(List.of(), 0, 12, 0));
        MockHttpServletRequest request = new MockHttpServletRequest();

        String page = controller.list(true, false, "tiles", 0, null, as("HANDLER"), request,
                new MockHttpServletResponse(), new ExtendedModelMap());
        String fragment = controller.list(false, false, null, 2, "true", as("HANDLER"), request,
                new MockHttpServletResponse(), new ExtendedModelMap());

        assertThat(page).isEqualTo("dcis/pages/arbitrationList");
        assertThat(fragment).isEqualTo("dcis/fragments/arbitrationResults");
        verify(query).search(eq(new ArbitrationFilter(true, false)), eq(PageSupport.pageRequest(1, 25)), any());
        verify(mapper).list(any(), eq(new ArbitrationFilter(true, false)), eq(true), any(), any());
    }

    @Test
    void theDetailLoadsTheJudgesForAnAdminOfAnActiveArbitration() {
        found();
        when(profiles.list(any(), any(), any())).thenReturn(new Page<>(List.of(), 0, 500, 0));

        assertThat(controller.detail(ID, as("ADMIN"), new MockHttpServletRequest(), new ExtendedModelMap()))
                .isEqualTo("dcis/pages/arbitrationDetail");
        assertThat(controller.detail(ID, as("HANDLER"), new MockHttpServletRequest(), new ExtendedModelMap()))
                .isEqualTo("dcis/pages/arbitrationDetail");

        verify(profiles).list(eq(new UserProfileFilter(UserRole.JUDGE, false)), any(), any());
        verify(query).findById(eq(ID), eq(true), any());
        verify(query).findById(eq(ID), eq(false), any());
    }

    @Test
    void anUnknownOrHiddenArbitrationIsNotFound() {
        when(query.findById(eq(ID), anyBoolean(), any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.detail(ID, as("HANDLER"), new MockHttpServletRequest(),
                new ExtendedModelMap())).isInstanceOf(ArbitrationNotFoundException.class);
    }

    @Test
    void theStartFormNeedsASubjectThatTheUserMayChallenge() {
        when(query.mayStart(eq(ArbitrationSubject.debrief(SUBJECT)), any())).thenReturn(true);

        assertThat(controller.newForm("DEBRIEF", SUBJECT.toString(), null, null, as("HANDLER"),
                new MockHttpServletRequest(), new ExtendedModelMap())).isEqualTo("dcis/pages/arbitrationForm");
        assertThatThrownBy(() -> controller.newForm("REPORT", SUBJECT.toString(), null, null, as("HANDLER"),
                new MockHttpServletRequest(), new ExtendedModelMap()))
                .isInstanceOf(ArbitrationSubjectNotFoundException.class);
        assertThatThrownBy(() -> controller.newForm("nonsense", "x", null, null, as("HANDLER"),
                new MockHttpServletRequest(), new ExtendedModelMap()))
                .isInstanceOf(ArbitrationSubjectNotFoundException.class);
    }

    @Test
    void aStartedArbitrationLeadsToItsPageWithAToast() {
        when(command.create(any(), any(), any())).thenReturn(stored());
        MockHttpServletRequest request = new MockHttpServletRequest();

        String view = controller.create(startInput("DEBRIEF", SUBJECT.toString()), as("HANDLER"), request,
                new MockHttpServletResponse(), new ExtendedModelMap());

        assertThat(view).isEqualTo("redirect:/arbitrations/" + ID);
        assertThat(request.getAttribute(View.RESPONSE_STATUS_ATTRIBUTE)).isEqualTo(HttpStatus.SEE_OTHER);
        ArgumentCaptor<Arbitration> draft = ArgumentCaptor.forClass(Arbitration.class);
        verify(command).create(draft.capture(), isNull(), any(OperativeCaller.class));
        assertThat(draft.getValue().getSubject()).isEqualTo(ArbitrationSubject.debrief(SUBJECT));
        assertThat(draft.getValue().getName()).isEqualTo("Name");
    }

    @Test
    void aRejectedStartShowsTheFormAgainAndAMalformedSubjectIsNotFound() {
        doThrow(invalid()).when(command).create(any(), any(), any());
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThat(controller.create(startInput("REPORT", SUBJECT.toString()), as("HANDLER"),
                new MockHttpServletRequest(), response, new ExtendedModelMap())).isEqualTo("dcis/pages/arbitrationForm");
        assertThat(response.getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT.value());
        assertThatThrownBy(() -> controller.create(startInput("REPORT", null), as("HANDLER"),
                new MockHttpServletRequest(), new MockHttpServletResponse(), new ExtendedModelMap()))
                .isInstanceOf(ArbitrationSubjectNotFoundException.class);
    }

    @Test
    void theEditFormIsForTheEditorsOfAnArbitrationThatIsNotDeleted() {
        found();
        when(profiles.list(any(), any(), any())).thenReturn(new Page<>(List.of(), 0, 500, 0));

        assertThat(controller.editForm(ID, as("ADMIN"), new MockHttpServletRequest(), new ExtendedModelMap()))
                .isEqualTo("dcis/pages/arbitrationForm");
        verify(profiles).list(eq(UserProfileFilter.all()), any(), any());
        assertThatThrownBy(() -> controller.editForm(ID, as("HANDLER"), new MockHttpServletRequest(),
                new ExtendedModelMap())).isInstanceOf(OperativeAccessDeniedException.class);
        when(query.findById(eq(ID), anyBoolean(), any())).thenReturn(Optional.of(stored().toBuilder()
                .deleted(OffsetDateTime.now(Clock.systemUTC())).build()));
        assertThatThrownBy(() -> controller.editForm(ID, as("ADMIN"), new MockHttpServletRequest(),
                new ExtendedModelMap())).isInstanceOf(OperativeAccessDeniedException.class);
    }

    @Test
    void anEditIsSavedRejectedOrAConflict() {
        found();
        when(profiles.list(any(), any(), any())).thenReturn(new Page<>(List.of(), 0, 500, 0));
        MockHttpServletResponse rejected = new MockHttpServletResponse();

        assertThat(controller.edit(ID, editInput(), as("JUDGE"), new MockHttpServletRequest(),
                new MockHttpServletResponse(), new ExtendedModelMap()))
                .isEqualTo("redirect:/arbitrations/" + ID);
        doThrow(invalid()).when(command).update(any(), any(), any(), any(), any());
        assertThat(controller.edit(ID, editInput(), as("JUDGE"), new MockHttpServletRequest(), rejected,
                new ExtendedModelMap())).isEqualTo("dcis/pages/arbitrationForm");
        assertThat(rejected.getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT.value());
        doThrow(changed()).when(command).update(any(), any(), any(), any(), any());
        assertThat(controller.edit(ID, editInput(), as("JUDGE"), new MockHttpServletRequest(),
                new MockHttpServletResponse(), new ExtendedModelMap()))
                .isEqualTo("redirect:/arbitrations/" + ID + "?notice=arbitration-conflict");
        verify(command, org.mockito.Mockito.times(3)).update(eq(ID), any(), any(), eq("Entry"), any());
    }

    @Test
    void aJudgmentIsSavedRejectedOrAConflict() {
        found();
        MockHttpServletResponse rejected = new MockHttpServletResponse();

        assertThat(controller.conclude(ID, "Decided", CLAIM, PARTIES, "", " ", as("JUDGE"), new MockHttpServletRequest(),
                new MockHttpServletResponse(), new ExtendedModelMap()))
                .isEqualTo("redirect:/arbitrations/" + ID);
        verify(command).conclude(eq(ID), eq("Decided"), eq(new ArbitrationShown(CLAIM, PARTIES, "")), isNull(), any());
        doThrow(invalid()).when(command).conclude(any(), any(), any(), any(), any());
        assertThat(controller.conclude(ID, null, CLAIM, PARTIES, "", "Entry", as("JUDGE"), new MockHttpServletRequest(), rejected,
                new ExtendedModelMap())).isEqualTo("dcis/pages/arbitrationDetail");
        assertThat(rejected.getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT.value());
        verify(mapper).detail(any(), any(), any(), any(), any(), eq(""), any());
        assertThat(controller.conclude(ID, "Short", CLAIM, PARTIES, "", null, as("JUDGE"), new MockHttpServletRequest(),
                new MockHttpServletResponse(), new ExtendedModelMap())).isEqualTo("dcis/pages/arbitrationDetail");
        verify(mapper).detail(any(), any(), any(), any(), any(), eq("Short"), any());
        doThrow(changed()).when(command).conclude(any(), any(), any(), any(), any());
        assertThat(controller.conclude(ID, "Decided", CLAIM, PARTIES, "", null, as("JUDGE"), new MockHttpServletRequest(),
                new MockHttpServletResponse(), new ExtendedModelMap()))
                .isEqualTo("redirect:/arbitrations/" + ID + "?notice=arbitration-conflict");
    }

    @Test
    void deleteAndRestoreLeadToTheirToasts() {
        assertThat(controller.delete(ID, as("ADMIN"), new MockHttpServletRequest()))
                .isEqualTo("redirect:/arbitrations");
        assertThat(controller.restore(ID, as("ADMIN"), new MockHttpServletRequest()))
                .isEqualTo("redirect:/arbitrations/" + ID);
        verify(command).delete(eq(ID), any());
        verify(command).restore(eq(ID), any());
    }

    @Test
    void aManualAssignmentIsSavedBarredRejectedOrAConflict() {
        found();
        when(profiles.list(any(), any(), any())).thenReturn(new Page<>(List.of(), 0, 500, 0));
        MockHttpServletResponse rejected = new MockHttpServletResponse();

        assertThat(controller.assignJudge(ID, JUDGE.toString(), PROFILE.toString(), as("ADMIN"), new MockHttpServletRequest(),
                new MockHttpServletResponse(), new ExtendedModelMap()))
                .isEqualTo("redirect:/arbitrations/" + ID);
        verify(command).assignJudge(ID, JUDGE, PROFILE, new OperativeCallerFactory(SharedProfileAuthorities::profileIdOf).from(as("ADMIN")));
        doThrow(new ArbitrationJudgeConflictException(ID)).when(command).assignJudge(any(), any(), any(), any());
        assertThat(controller.assignJudge(ID, JUDGE.toString(), PROFILE.toString(), as("ADMIN"), new MockHttpServletRequest(),
                new MockHttpServletResponse(), new ExtendedModelMap()))
                .isEqualTo("redirect:/arbitrations/" + ID + "?notice=arbitration-judge-conflict");
        doThrow(invalid()).when(command).assignJudge(any(), any(), any(), any());
        assertThat(controller.assignJudge(ID, "no-uuid", PROFILE.toString(), as("ADMIN"), new MockHttpServletRequest(), rejected,
                new ExtendedModelMap())).isEqualTo("dcis/pages/arbitrationDetail");
        assertThat(rejected.getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT.value());
        verify(command).assignJudge(eq(ID), isNull(), eq(PROFILE), any());
        doThrow(changed()).when(command).assignJudge(any(), any(), any(), any());
        assertThat(controller.assignJudge(ID, JUDGE.toString(), PROFILE.toString(), as("ADMIN"), new MockHttpServletRequest(),
                new MockHttpServletResponse(), new ExtendedModelMap()))
                .isEqualTo("redirect:/arbitrations/" + ID + "?notice=arbitration-conflict");
    }

    @Test
    void theBlocklistIsChangedOrTheChangeIsRejected() {
        found();
        MockHttpServletResponse rejected = new MockHttpServletResponse();

        assertThat(controller.addBlock(ID, PROFILE.toString(), JUDGE.toString(), as("JUDGE"),
                new MockHttpServletRequest(), new MockHttpServletResponse(), new ExtendedModelMap()))
                .isEqualTo("redirect:/arbitrations/" + ID);
        verify(command).addBlock(eq(ID), eq(PROFILE), eq(JUDGE), any());
        doThrow(invalid()).when(command).addBlock(any(), any(), any(), any());
        assertThat(controller.addBlock(ID, null, null, as("JUDGE"), new MockHttpServletRequest(), rejected,
                new ExtendedModelMap())).isEqualTo("dcis/pages/arbitrationDetail");
        assertThat(rejected.getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT.value());
        assertThat(controller.removeBlock(ID, PROFILE.toString(), "x", as("JUDGE"), new MockHttpServletRequest()))
                .isEqualTo("redirect:/arbitrations/" + ID);
        verify(command).removeBlock(eq(ID), eq(PROFILE), isNull(), any());
        verify(profiles, never()).list(any(), any(), any());
    }
}
