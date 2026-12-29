/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.BlacklistEntry;
import de.paladinsinn.torg.dcis.application.port.in.FactionQuery;
import de.paladinsinn.torg.dcis.application.port.in.InvalidUserProfileException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.CommanderFactionsView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.Option;
import de.paladinsinn.torg.dcis.web.model.ProfileBlacklistFormView;
import de.paladinsinn.torg.dcis.web.model.ProfileBlacklistView;
import de.paladinsinn.torg.dcis.web.model.ProfileCommanderFactionsFormView;
import de.paladinsinn.torg.dcis.web.model.ProfileCommanderFactionsView;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.ui.ConcurrentModel;
import org.springframework.web.servlet.View;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The DCIS tabs of the shared profile pages (ADR-056, ADR-064): the redirects of the former tab names, the content of
 * the Blacklist and the Commander factions tabs, and their forms. The use cases are mocked; all data is synthetic.
 */
class UserProfileTabsPagesControllerTest {
    private static final UUID ID = UUID.fromString("90000000-0000-4000-8000-0000000000c1");
    private static final UUID SEEN = UUID.fromString("90000000-0000-4000-8000-0000000000c2");
    private static final UUID HIDDEN = UUID.fromString("90000000-0000-4000-8000-0000000000c3");
    private static final UUID NEW = UUID.fromString("90000000-0000-4000-8000-0000000000c4");
    private static final String PROFILE = "/user-profile/" + ID;

    private final UserProfileQuery query = mock(UserProfileQuery.class);
    private final UserProfileCommand command = mock(UserProfileCommand.class);
    private final OperativeCallerFactory callers = mock(OperativeCallerFactory.class);
    private final FactionSelection selection = mock(FactionSelection.class);
    private final DcisViewMapper views = mock(DcisViewMapper.class);
    private final FactionQuery factionQuery = mock(FactionQuery.class);
    private final FactionViewMapper factionViews = mock(FactionViewMapper.class);
    private final Authentication auth = mock(Authentication.class);
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final ConcurrentModel model = new ConcurrentModel();
    private final Frame frame = new Frame(null, "/ctx", "f", null, List.of(), List.of(), true, false, "alice", null,
            PROFILE, List.of());
    private final OperativeCaller owner = new OperativeCaller("alice", Set.of("HANDLER", "COMMANDER"), "iss", "sub", ID);
    private final OperativeCaller judge = new OperativeCaller("judy", Set.of("JUDGE"), "iss", "judy", SEEN);
    private final List<Faction> factions = List.of(Faction.builder().slug("f").name("Faction").cosm("core-earth")
            .build());
    private UserProfileTabsPagesController controller;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        controller = new UserProfileTabsPagesController(query, command, callers, selection, views, factionQuery,
                factionViews, TestLocalizer.create());
        request.setContextPath("/ctx");
        when(callers.from(auth)).thenReturn(owner);
        when(selection.current(request)).thenReturn("f");
        when(views.frame(any(), any(), any())).thenReturn(frame);
        when(factionQuery.list(new PageRequest(0, 100))).thenReturn(new Page<>(factions, 0, 100, 1));
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    private static UserProfile profile(final UserRole... roles) {
        return UserProfile.builder().id(ID).version(4).issuer("iss").subject("sub").userName("alice").name("Alice")
                .roles(Set.of(roles)).blacklist(Set.of(SEEN)).commanderFactions(Set.of("f")).build();
    }

    @Test
    void theFormerTabNamesLeadToTheTabsOfTheSharedPage() {
        assertThat(controller.formerOperativesTab(ID)).isEqualTo("redirect:" + PROFILE + "?tab=operatives");
        assertThat(controller.formerCommanderTab(ID)).isEqualTo("redirect:" + PROFILE + "?tab=briefings");
    }

    @Test
    void theBlacklistTabNamesTheBlockedProfilesAndHidesTheOnesTheViewerMayNotSee() {
        when(query.blacklisted(ID, owner)).thenReturn(List.of(new BlacklistEntry(SEEN, "Bob"),
                new BlacklistEntry(HIDDEN, null)));

        assertThat(controller.blacklist(ID, auth, request, model)).isEqualTo("dcis/fragments/profileBlacklist");

        ProfileBlacklistView view = (ProfileBlacklistView) model.getAttribute("view");
        assertThat(view.blocked()).containsExactly("Bob", "Hidden user profile " + HIDDEN);
        assertThat(view.editUrl()).isEqualTo("/ctx" + PROFILE + "/blacklist/edit");
        assertThat(view.t()).isNotNull();
    }

    @Test
    void theBlacklistFormSelectsTheBlockedCandidates() {
        when(query.get(ID, owner)).thenReturn(profile(UserRole.HANDLER));
        when(query.blacklistCandidates(ID, owner)).thenReturn(List.of(new BlacklistEntry(SEEN, "Bob"),
                new BlacklistEntry(NEW, "Carol")));

        assertThat(controller.blacklistForm(ID, auth, request, model)).isEqualTo("dcis/pages/profileBlacklistForm");

        ProfileBlacklistFormView view = (ProfileBlacklistFormView) model.getAttribute("view");
        assertThat(view.candidates()).containsExactly(new Option(SEEN.toString(), "Bob", true),
                new Option(NEW.toString(), "Carol", false));
        assertThat(view.frame()).isSameAs(frame);
        assertThat(view.id()).isEqualTo(ID.toString());
        assertThat(view.name()).isEqualTo("Alice");
        assertThat(view.action()).isEqualTo("/ctx" + PROFILE + "/blacklist/edit");
        assertThat(view.cancelUrl()).isEqualTo("/ctx" + PROFILE + "?tab=blacklist");
        assertThat(view.historyEntry()).isEmpty();
        assertThat(view.errors()).isEmpty();
    }

    @Test
    void anUnchangedOrReducedBlacklistLeadsBackToItsTab() {
        when(query.get(ID, owner)).thenReturn(profile(UserRole.HANDLER));

        String target = controller.updateBlacklist(ID, null, null, " ", auth, request, response, model);

        assertThat(target).isEqualTo("redirect:" + PROFILE + "?tab=blacklist");
        assertThat(request.getAttribute(View.RESPONSE_STATUS_ATTRIBUTE)).isEqualTo(HttpStatus.SEE_OTHER);
        verify(command).updateBlacklist(ID, Set.of(), Set.of(), null, owner);
        verify(query, never()).arbitrationsKeepingJudge(any(), anyCollection(), any());
    }

    @Test
    void aNewEntryThatIsTheJudgeOfAnArbitrationShowsTheToastThatTheJudgeStays() {
        when(query.get(ID, owner)).thenReturn(profile(UserRole.HANDLER));
        when(query.arbitrationsKeepingJudge(ID, Set.of(NEW), owner)).thenReturn(List.of(HIDDEN));

        String target = controller.updateBlacklist(ID, List.of(SEEN, NEW), List.of(SEEN), "Text", auth, request, response, model);

        assertThat(target).isEqualTo("redirect:" + PROFILE + "?tab=blacklist&notice=arbitration-judge-stays");
        verify(command).updateBlacklist(ID, Set.of(SEEN, NEW), Set.of(SEEN), "Text", owner);
    }

    @Test
    void aNewEntryWithoutArbitrationLeadsBackToTheTabWithoutToast() {
        when(query.get(ID, owner)).thenReturn(profile(UserRole.HANDLER));
        when(query.arbitrationsKeepingJudge(ID, Set.of(NEW), owner)).thenReturn(List.of());

        assertThat(controller.updateBlacklist(ID, List.of(NEW), List.of(SEEN), null, auth, request, response, model))
                .isEqualTo("redirect:" + PROFILE + "?tab=blacklist");
    }

    @Test
    void anInvalidBlacklistShowsTheFormAgainWithTheEntriesAndTheErrors() {
        when(query.get(ID, owner)).thenReturn(profile(UserRole.HANDLER));
        when(query.blacklistCandidates(ID, owner)).thenReturn(List.of(new BlacklistEntry(SEEN, "Bob"),
                new BlacklistEntry(NEW, null)));
        doThrow(new InvalidUserProfileException(List.of(Violation.of("blacklist", "violation.blacklist-self"))))
                .when(command).updateBlacklist(eq(ID), any(), any(), any(), eq(owner));

        String view = controller.updateBlacklist(ID, List.of(NEW), List.of(SEEN), "Why", auth, request, response, model);

        assertThat(view).isEqualTo("dcis/pages/profileBlacklistForm");
        assertThat(response.getStatus()).isEqualTo(422);
        ProfileBlacklistFormView form = (ProfileBlacklistFormView) model.getAttribute("view");
        assertThat(form.candidates()).containsExactly(new Option(SEEN.toString(), "Bob", false),
                new Option(NEW.toString(), "Hidden user profile " + NEW, true));
        assertThat(form.shown()).as("the refused form keeps what it showed at first").containsExactly(SEEN);
        assertThat(form.historyEntry()).isEqualTo("Why");
        assertThat(form.errors()).hasSize(1).first().asString().isNotBlank().doesNotStartWith("violation.");
    }

    @Test
    void theOwnerOfACommanderProfileSeesTheFactionsAndTheLinkToTheForm() {
        UserProfile profile = profile(UserRole.COMMANDER);
        CommanderFactionsView chosen = new CommanderFactionsView(false, null, Set.of(), List.of());
        when(query.get(ID, owner)).thenReturn(profile);
        when(factionViews.commanderFactions(factions, Set.of("f"), false, null, Set.of())).thenReturn(chosen);

        assertThat(controller.commanderFactions(ID, auth, request, model))
                .isEqualTo("dcis/fragments/profileCommanderFactions");

        ProfileCommanderFactionsView view = (ProfileCommanderFactionsView) model.getAttribute("view");
        assertThat(view.commander()).isTrue();
        assertThat(view.factions()).isSameAs(chosen);
        assertThat(view.editUrl()).isEqualTo("/ctx" + PROFILE + "/commander-factions/edit");
        assertThat(view.t()).isNotNull();
    }

    @Test
    void aJudgeSeesTheFactionsOfACommanderButNoLinkToTheForm() {
        when(callers.from(auth)).thenReturn(judge);
        when(query.get(ID, judge)).thenReturn(profile(UserRole.COMMANDER));

        controller.commanderFactions(ID, auth, request, model);

        ProfileCommanderFactionsView view = (ProfileCommanderFactionsView) model.getAttribute("view");
        assertThat(view.commander()).isTrue();
        assertThat(view.editUrl()).isNull();
    }

    @Test
    void aProfileWithoutTheCommanderRoleHasNoFormOfTheFactions() {
        when(query.get(ID, owner)).thenReturn(profile(UserRole.HANDLER));

        controller.commanderFactions(ID, auth, request, model);

        ProfileCommanderFactionsView view = (ProfileCommanderFactionsView) model.getAttribute("view");
        assertThat(view.commander()).isFalse();
        assertThat(view.editUrl()).isNull();
    }

    @Test
    void aHiddenProfileAnswersLikeAMissingOne() {
        when(query.get(ID, owner)).thenThrow(new OperativeAccessDeniedException("alice", ID));

        assertThatThrownBy(() -> controller.commanderFactions(ID, auth, request, model))
                .isInstanceOf(UserProfileNotFoundException.class);
        assertThatThrownBy(() -> controller.blacklistForm(ID, auth, request, model))
                .isInstanceOf(UserProfileNotFoundException.class);
        verifyNoInteractions(command);
    }

    @Test
    void theOwnerOpensTheFormOfTheCommanderFactions() {
        CommanderFactionsView choices = new CommanderFactionsView(true, "/ctx" + PROFILE + "/commander-factions/edit",
                Set.of("f"), List.of());
        when(query.get(ID, owner)).thenReturn(profile(UserRole.COMMANDER));
        when(factionViews.commanderFactions(factions, Set.of("f"), true,
                "/ctx" + PROFILE + "/commander-factions/edit", Set.of("f"))).thenReturn(choices);

        assertThat(controller.commanderFactionsForm(ID, auth, request, model))
                .isEqualTo("dcis/pages/profileCommanderFactionsForm");

        ProfileCommanderFactionsFormView view = (ProfileCommanderFactionsFormView) model.getAttribute("view");
        assertThat(view.factions()).isSameAs(choices);
        assertThat(view.frame()).isSameAs(frame);
        assertThat(view.id()).isEqualTo(ID.toString());
        assertThat(view.name()).isEqualTo("Alice");
        assertThat(view.cancelUrl()).isEqualTo("/ctx" + PROFILE + "?tab=commander-factions");
        assertThat(view.errors()).isEmpty();
    }

    @Test
    void aJudgeMayNotOpenTheFormOfTheCommanderFactions() {
        when(callers.from(auth)).thenReturn(judge);
        when(query.get(ID, judge)).thenReturn(profile(UserRole.COMMANDER));

        assertThatThrownBy(() -> controller.commanderFactionsForm(ID, auth, request, model))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThat(model.getAttribute("view")).isNull();
    }

    @Test
    void changedCommanderFactionsLeadBackToTheirTab() {
        when(query.get(ID, owner)).thenReturn(profile(UserRole.COMMANDER));

        assertThat(controller.updateCommanderFactions(ID, List.of("f"), List.of("old"), auth, request, response, model))
                .isEqualTo("redirect:" + PROFILE + "?tab=commander-factions");
        assertThat(controller.updateCommanderFactions(ID, null, null, auth, request, response, model))
                .isEqualTo("redirect:" + PROFILE + "?tab=commander-factions");

        verify(command).updateCommanderFactions(ID, Set.of("f"), Set.of("old"), owner);
        verify(command).updateCommanderFactions(ID, Set.of(), Set.of(), owner);
    }

    @Test
    void invalidCommanderFactionsShowTheFormAgainWithTheChoiceAndTheErrors() {
        when(query.get(ID, owner)).thenReturn(profile(UserRole.HANDLER));
        doThrow(new InvalidUserProfileException(List.of(Violation.of("commanderFactions",
                "violation.commander-role-required"))))
                .when(command).updateCommanderFactions(ID, Set.of("f"), Set.of("old"), owner);

        String view = controller.updateCommanderFactions(ID, List.of("f"), List.of("old"), auth, request, response, model);

        assertThat(view).isEqualTo("dcis/pages/profileCommanderFactionsForm");
        assertThat(response.getStatus()).isEqualTo(422);
        ProfileCommanderFactionsFormView form = (ProfileCommanderFactionsFormView) model.getAttribute("view");
        assertThat(form.errors()).hasSize(1);
        verify(factionViews).commanderFactions(factions, Set.of("f"), true,
                "/ctx" + PROFILE + "/commander-factions/edit", Set.of("old"));
    }
}
