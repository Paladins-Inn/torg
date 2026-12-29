/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import de.paladinsinn.torg.core.persistence.history.web.HistoryForm;
import de.paladinsinn.torg.core.persistence.history.web.HistoryOption;
import de.paladinsinn.torg.core.persistence.history.web.HistoryView;
import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.in.DiscordLink;
import de.paladinsinn.torg.core.security.application.port.in.InvalidProfileException;
import de.paladinsinn.torg.core.security.application.port.in.Page;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.application.port.out.ProfileExtension;
import de.paladinsinn.torg.core.security.domain.HistoryVisibility;
import de.paladinsinn.torg.core.security.domain.ProfileAttributeDefinition;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.domain.Violation;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.DetailView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.FragmentContext;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.Tab;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static de.paladinsinn.torg.core.security.web.WebFixtures.ISSUER;
import static de.paladinsinn.torg.core.security.web.WebFixtures.NOW;
import static de.paladinsinn.torg.core.security.web.WebFixtures.OTHER_ID;
import static de.paladinsinn.torg.core.security.web.WebFixtures.OWNER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * The shared profile pages with the extensions of the role policy of the DCIS (ADR-053, ADR-056, ADR-064): the view of a
 * manager and of an anonymous reader, the resignation, the lifecycle of managers and owners, the history with manual
 * entries, the public tabs of the extensions, and the switches of the Discord link and the DriveThruRPG key.
 */
@ExtendWith(MockitoExtension.class)
class UserProfilePagesRulesTest {
    private static final String BASE = "/user-profile";
    private static final UUID JUDGE_ID = UUID.fromString("0a200000-0000-4000-8000-000000000001");
    private static final ProfileAccess ACCESS = new ProfileAccess(Fixtures.dcisPolicy(true));
    private static final UserProfileWebSettings SETTINGS = new UserProfileWebSettings("/user-profile",
            "app/userProfilePage", "/login", "X-API-Key", "/link", 20, false, false);

    @Mock
    private UserProfileQuery query;
    @Mock
    private UserProfileCommand command;
    @Mock
    private DiscordLink discord;
    @Mock
    private AccountLifecycle lifecycle;
    private MockMvc mvc;
    private UserProfileViews views;

    @BeforeEach
    void setUp() {
        lenient().when(query.visibleAttributes(any(), any())).thenReturn(Map.of());
        views = new UserProfileViews(ACCESS, WebFixtures.lifetime(), SETTINGS, WebFixtures.time(),
                List.of(extension()), WebFixtures.CLOCK, WebFixtures.messages());
        var controller = new UserProfilePagesController(query, command, discord, lifecycle, ACCESS,
                new SecurityCallerFactory(Fixtures.dcisCatalogue()), views, SETTINGS);
        mvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new UserProfilePagesExceptionHandler(SETTINGS)).build();
    }

    private static ProfileExtension extension() {
        return new ProfileExtension() {
            @Override
            public List<Violation> violationsOf(final UserProfile profile, final ProfileAttributeDefinition definition,
                                                final String value) {
                return List.of();
            }

            @Override
            public List<ProfilePageFragment> fragments() {
                return List.of(new ProfilePageFragment("operatives", "app/operatives", "app.tab.operatives", true),
                        new ProfilePageFragment("factions", "app/profileFactions", "app.tab.factions"));
            }
        };
    }

    private static Authentication user(final UUID profileId, final String subject, final String... roles) {
        List<GrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new UserProfileAuthority(profileId));
        for (String role : roles) {
            authorities.add(new SimpleGrantedAuthority(Fixtures.dcisCatalogue().authorityOf(role)));
        }
        Jwt jwt = Jwt.withTokenValue("synthetic").header("alg", "none").claim("iss", ISSUER).claim("sub", subject)
                .build();
        return new TestingAuthenticationToken(jwt, "n/a", authorities);
    }

    private static Authentication judge() {
        return user(JUDGE_ID, "judge", Fixtures.JUDGE);
    }

    private static UserProfile closedOwner(final String... roles) {
        return WebFixtures.owner(roles).close(java.time.Period.ofYears(3), WebFixtures.CLOCK);
    }

    private static DetailView detail(final MvcResult result) {
        assertThat(result.getModelAndView()).isNotNull();
        return ((UserProfilePage) result.getModelAndView().getModel().get(UserProfilePage.MODEL)).detail();
    }

    @Test
    void aManagerSeesTheDataWithoutContactDataAndClosesOrRestores() throws Exception {
        when(query.get(eq(OWNER_ID), any())).thenReturn(WebFixtures.owner(Fixtures.HANDLER));

        DetailView view = detail(mvc.perform(get(BASE + "/" + OWNER_ID).principal(judge())).andReturn());

        assertThat(view.facts()).extracting(UserProfileViewModels.Fact::label).contains("Time zone")
                .doesNotContain("Email address", "Issuer");
        assertThat(view.discord()).isNull();
        assertThat(view.driveThru()).isNull();
        assertThat(view.tabs()).extracting(Tab::id)
                .containsExactly("details", "api-keys", "operatives", "factions", "history");
        assertThat(view.editUrl()).isEqualTo(BASE + "/" + OWNER_ID + "/edit");
        assertThat(view.admin().closeAction()).isEqualTo(BASE + "/" + OWNER_ID + "/close");
        assertThat(view.admin().lockAction()).isNull();
        assertThat(view.admin().holdAction()).isNull();
        assertThat(view.roleForm().reloadAction()).isEqualTo(BASE + "/" + OWNER_ID + "/roles/reload");
        assertThat(view.roleForm().changesRoles()).as("managers grant nothing").isFalse();

        when(query.get(eq(OWNER_ID), any())).thenReturn(closedOwner());
        DetailView closed = detail(mvc.perform(get(BASE + "/" + OWNER_ID).principal(judge())).andReturn());
        assertThat(closed.admin().restoreAction()).isEqualTo(BASE + "/" + OWNER_ID + "/restore");
        assertThat(closed.admin().closeAction()).isNull();
    }

    @Test
    void theOwnerSetsSelfServiceRolesResignsAndRestoresTheOwnProfile() throws Exception {
        when(query.get(eq(OWNER_ID), any())).thenReturn(WebFixtures.owner(Fixtures.HANDLER, Fixtures.JUDGE));
        Authentication owner = user(OWNER_ID, "owner", Fixtures.HANDLER, Fixtures.JUDGE);

        DetailView view = detail(mvc.perform(get(BASE + "/" + OWNER_ID).principal(owner)).andReturn());

        assertThat(view.roleForm().fixed()).extracting(UserProfileViewModels.RoleChoice::value)
                .containsExactly(Fixtures.COMMANDER, Fixtures.HANDLER);
        assertThat(view.roleForm().resigns()).isTrue();
        assertThat(view.roleForm().resign()).extracting(UserProfileViewModels.RoleChoice::value)
                .containsExactly(Fixtures.JUDGE);
        assertThat(view.roleForm().resignAction()).isEqualTo(BASE + "/" + OWNER_ID + "/roles/resign");
        assertThat(view.admin()).as("the owner closes the own account with its own button").isNull();
        assertThat(view.tabs()).extracting(Tab::id).doesNotContain("connections");

        when(query.get(eq(OWNER_ID), any())).thenReturn(closedOwner(Fixtures.HANDLER));
        DetailView closed = detail(mvc.perform(get(BASE + "/" + OWNER_ID)
                .principal(user(OWNER_ID, "owner"))).andReturn());
        assertThat(closed.admin().restoreAction()).isEqualTo(BASE + "/" + OWNER_ID + "/restore");
        assertThat(closed.admin().lockAction()).isNull();
    }

    @Test
    void theResignationRedirectsOrShowsTheViolation() throws Exception {
        when(query.get(eq(OWNER_ID), any())).thenReturn(WebFixtures.owner(Fixtures.HANDLER));
        mvc.perform(post(BASE + "/" + OWNER_ID + "/roles/resign").param("role", Fixtures.JUDGE)
                .principal(user(OWNER_ID, "owner", Fixtures.JUDGE))).andReturn();
        verify(command).resignRole(eq(OWNER_ID), eq(Fixtures.JUDGE), any());

        when(command.resignRole(eq(OWNER_ID), eq(Fixtures.HANDLER), any())).thenThrow(new InvalidProfileException(
                List.of(Violation.of("role", Violation.RESIGN_ROLE, Fixtures.HANDLER))));
        var refused = mvc.perform(post(BASE + "/" + OWNER_ID + "/roles/resign").param("role", Fixtures.HANDLER)
                .principal(user(OWNER_ID, "owner"))).andReturn();
        assertThat(refused.getResponse().getStatus()).isEqualTo(422);
        assertThat(detail(refused).errors()).containsExactly("Role: you cannot resign the role handler.");
    }

    @Test
    void anAnonymousReaderSeesThePublicProfileAndItsPublicTabsOnly() throws Exception {
        when(query.get(eq(OWNER_ID), any())).thenReturn(WebFixtures.owner(Fixtures.HANDLER));

        DetailView view = detail(mvc.perform(get(BASE + "/" + OWNER_ID)).andReturn());

        assertThat(view.tabs()).extracting(Tab::id).containsExactly("details", "operatives", "history");
        assertThat(view.editUrl()).isNull();
        assertThat(view.roleForm()).isNull();
        assertThat(view.admin()).isNull();
        assertThat(view.listUrl()).isNull();

        var tab = mvc.perform(get(BASE + "/" + OWNER_ID + "/tabs/operatives")).andReturn();
        assertThat(tab.getModelAndView().getViewName()).isEqualTo("app/operatives");
        FragmentContext context = (FragmentContext) tab.getModelAndView().getModel().get("context");
        assertThat(context.manages()).isFalse();
        assertThat(context.viewerProfileId()).isNull();
        assertThat(context.viewerRoles()).isEmpty();

        var managedTab = mvc.perform(get(BASE + "/" + OWNER_ID + "/tabs/factions").principal(judge())).andReturn();
        FragmentContext managed = (FragmentContext) managedTab.getModelAndView().getModel().get("context");
        assertThat(managed.manages()).isTrue();
        assertThat(managed.viewerProfileId()).isEqualTo(JUDGE_ID.toString());
        assertThat(managed.viewerRoles()).containsExactly(Fixtures.JUDGE);
        assertThat(mvc.perform(get(BASE + "/" + OWNER_ID + "/tabs/factions")).andReturn().getResponse()
                .getStatus()).isEqualTo(404);
    }

    @Test
    void theHistoryOffersTheManualEntriesAndLabelsTheVisibility() throws Exception {
        when(query.history(eq(OWNER_ID), any(), any())).thenReturn(new Page<>(List.of(new ProfileHistoryEvent(
                UUID.randomUUID(), OWNER_ID, JUDGE_ID, ProfileHistoryType.NOTE, "A note", NOW,
                HistoryVisibility.SECRET)), 0, 20, 1));
        when(query.manualHistoryVisibilities(eq(OWNER_ID), any())).thenReturn(EnumSet.allOf(HistoryVisibility.class));

        var result = mvc.perform(get(BASE + "/" + OWNER_ID + "/history").principal(judge())).andReturn();

        HistoryView view = (HistoryView) result.getModelAndView().getModel().get("view");
        assertThat(view.rows()).singleElement().satisfies(row -> {
            assertThat(row.badge()).isEqualTo("Secret");
            assertThat(row.type()).isEqualTo("Note");
        });
        assertThat(view.url()).isEqualTo(BASE + "/" + OWNER_ID + "/history");
        assertThat(view.form().types()).extracting(HistoryOption::value)
                .containsExactly("public", "private", "secret");
        assertThat(view.form().maxLength()).isEqualTo(ProfileHistoryEvent.MAX_DATA_LENGTH);
        assertThat(view.form().errors()).isEmpty();
    }

    @Test
    void aManualEntryIsAddedOrRefusedWithItsErrors() throws Exception {
        when(query.history(eq(OWNER_ID), any(), any())).thenReturn(new Page<>(List.of(), 0, 20, 0));
        var added = mvc.perform(post(BASE + "/" + OWNER_ID + "/history").param("visibility", "private")
                .param("data", "A note").principal(judge())).andReturn();
        assertThat(added.getModelAndView().getViewName()).isEqualTo("torg/history/history");
        verify(command).addHistoryEntry(eq(OWNER_ID), eq(HistoryVisibility.PRIVATE), eq("A note"), any());

        when(query.manualHistoryVisibilities(eq(OWNER_ID), any())).thenReturn(EnumSet.allOf(HistoryVisibility.class));
        when(command.addHistoryEntry(eq(OWNER_ID), isNull(), eq(""), any())).thenThrow(new InvalidProfileException(
                List.of(Violation.of("data", Violation.REQUIRED))));
        var refused = mvc.perform(post(BASE + "/" + OWNER_ID + "/history").param("visibility", "loud")
                .principal(judge())).andReturn();
        assertThat(refused.getResponse().getStatus()).isEqualTo(422);
        assertThat(((HistoryView) refused.getModelAndView().getModel().get("view")).form().errors())
                .containsExactly(new HistoryForm.Error(HistoryForm.TEXT_INPUT, "Text is required."));
    }

    @Test
    void theSwitchedOffConnectionsAnswerNotFound() throws Exception {
        Authentication owner = user(OWNER_ID, "owner");
        for (String path : List.of("/discord/code", "/discord/delete", "/drivethrurpg-key",
                "/drivethrurpg-key/delete")) {
            assertThat(mvc.perform(post(BASE + "/" + OWNER_ID + path).principal(owner)).andReturn().getResponse()
                    .getStatus()).as(path).isEqualTo(404);
        }
        verifyNoInteractions(discord, command);
    }

    @Test
    void theViewsOfTheHistoryWithoutFormAndTheContextOfTheOldConstructors() {
        var request = new org.springframework.mock.web.MockHttpServletRequest();
        var page = new Page<>(List.of(new ProfileHistoryEvent(UUID.randomUUID(), OTHER_ID, null,
                ProfileHistoryType.CREATED, null, NOW)), 0, 20, 1);
        HistoryView view = views.history(request, OTHER_ID, page, Set.of(), null, List.of(), WebFixtures.EN);
        assertThat(view.form()).isNull();
        assertThat(view.rows()).singleElement().satisfies(row -> assertThat(row.badge()).isEqualTo("Public"));
        var context = new FragmentContext("id", true, false, true, "/p", null, WebFixtures.EN);
        assertThat(context.manages()).isTrue();
        assertThat(context.viewerRoles()).isEmpty();
        assertThat(new FragmentContext("id", false, false, true, "/p", null, WebFixtures.EN, false, null, null)
                .viewerRoles()).isEmpty();
        var roles = new UserProfileViewModels.RoleForm("/r", List.of(), List.of(), null);
        assertThat(roles.resign()).isEmpty();
        assertThat(roles.resigns()).isFalse();
        assertThat(new UserProfileViewModels.RoleForm("/r", List.of(), List.of(), null, null, "/x").resigns())
                .isFalse();
        SecurityCaller anonymous = SecurityCaller.anonymous();
        assertThat(views.fragmentContext(request, WebFixtures.owner(), anonymous, WebFixtures.EN).owner()).isFalse();
    }
}
