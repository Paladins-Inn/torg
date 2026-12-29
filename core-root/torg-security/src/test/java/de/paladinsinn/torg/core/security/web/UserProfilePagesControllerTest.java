/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import de.paladinsinn.torg.core.persistence.history.web.HistoryRow;
import de.paladinsinn.torg.core.persistence.history.web.HistoryView;
import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.core.security.application.port.in.DiscordLink;
import de.paladinsinn.torg.core.security.application.port.in.IdentityProviderUnavailableException;
import de.paladinsinn.torg.core.security.application.port.in.InvalidProfileException;
import de.paladinsinn.torg.core.security.application.port.in.IssuedLinkCode;
import de.paladinsinn.torg.core.security.application.port.in.Page;
import de.paladinsinn.torg.core.security.application.port.in.PageRequest;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccessDeniedException;
import de.paladinsinn.torg.core.security.application.port.in.ProfileNotFoundException;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileChanges;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileFilter;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.domain.Violation;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.DetailView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.ErrorView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.FormView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.ListView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.Tab;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static de.paladinsinn.torg.core.security.web.WebFixtures.ADMIN_ID;
import static de.paladinsinn.torg.core.security.web.WebFixtures.EDITOR;
import static de.paladinsinn.torg.core.security.web.WebFixtures.NOW;
import static de.paladinsinn.torg.core.security.web.WebFixtures.OTHER_ID;
import static de.paladinsinn.torg.core.security.web.WebFixtures.OWNER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * The shared profile pages with mocked use cases (ADR-064): routes, permissions of the forms, redirects, the layout
 * hook, the HTMX fragments, and the error pages.
 */
@ExtendWith(MockitoExtension.class)
class UserProfilePagesControllerTest {
    private static final String BASE = "/user-profile";
    private static final String LAYOUT = "app/userProfilePage";

    @Mock
    private UserProfileQuery query;
    @Mock
    private UserProfileCommand command;
    @Mock
    private DiscordLink discord;
    @Mock
    private AccountLifecycle lifecycle;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        setUp(true);
    }

    private void setUp(final boolean leanList) {
        WebFixtures.answerAttributes(query, leanList);
        var controller = new UserProfilePagesController(query, command, discord, lifecycle,
                WebFixtures.access(leanList), new SecurityCallerFactory(WebFixtures.catalogue()),
                WebFixtures.views(leanList), WebFixtures.settings());
        mvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new UserProfilePagesExceptionHandler(WebFixtures.settings())).build();
    }

    private static UserProfilePage page(final MvcResult result) {
        assertThat(result.getModelAndView()).isNotNull();
        assertThat(result.getModelAndView().getViewName()).isEqualTo(LAYOUT);
        return (UserProfilePage) result.getModelAndView().getModel().get(UserProfilePage.MODEL);
    }

    private static Page<UserProfile> pageOf(final UserProfile... profiles) {
        return new Page<>(List.of(profiles), 0, 20, 45);
    }

    // ---- list ----

    @Test
    void theAdminSeesTheFullListWithTheStateFilter() throws Exception {
        when(query.list(any(), any(), any())).thenReturn(pageOf(WebFixtures.other()));

        var result = mvc.perform(get(BASE).param("text", " Name ").param("role", Fixtures.CHIEF)
                .param("includeLocked", "true").param("includeClosed", "true").param("page", "0")
                .principal(WebFixtures.admin())).andReturn();

        var page = page(result);
        assertThat(page.kind()).isEqualTo(UserProfilePage.Kind.LIST);
        assertThat(page.title()).isEqualTo("User profiles");
        ListView view = page.list();
        assertThat(view.lean()).isFalse();
        assertThat(view.mayFilterState()).isTrue();
        assertThat(view.text()).isEqualTo("Name");
        assertThat(view.rows()).singleElement().satisfies(row -> {
            assertThat(row.url()).isEqualTo(BASE + "/" + OTHER_ID);
            assertThat(row.status()).isEqualTo("Active");
        });
        assertThat(view.paging().nextUrl()).contains("page=2", "includeLocked=true", "includeClosed=true",
                "role=chief-editor", "text=Name");
        var filter = ArgumentCaptor.forClass(UserProfileFilter.class);
        var request = ArgumentCaptor.forClass(PageRequest.class);
        verify(query).list(filter.capture(), request.capture(), any());
        assertThat(filter.getValue()).isEqualTo(new UserProfileFilter(Fixtures.CHIEF, "Name", true, true));
        assertThat(request.getValue().page()).isZero();
    }

    @Test
    void theChiefEditorSeesTheLeanListAndHtmxGetsOnlyTheResults() throws Exception {
        when(query.list(any(), any(), any())).thenReturn(new Page<>(List.of(WebFixtures.other(EDITOR)), 1, 20, 45));

        var result = mvc.perform(get(BASE + "/").param("role", " ").param("page", "2").header("HX-Request", "true")
                .principal(WebFixtures.chief())).andReturn();

        assertThat(result.getModelAndView().getViewName()).isEqualTo("torg/user-profile/results");
        ListView view = (ListView) result.getModelAndView().getModel().get("view");
        assertThat(view.lean()).isTrue();
        assertThat(view.mayFilterState()).isFalse();
        assertThat(view.rows().getFirst().roles()).containsExactly("Editor of SYN1");
        assertThat(view.paging().previousUrl()).contains("page=1");
        var filter = ArgumentCaptor.forClass(UserProfileFilter.class);
        verify(query).list(filter.capture(), any(), any());
        assertThat(filter.getValue().role()).isNull();
    }

    @Test
    void aRestoredHtmxHistoryGetsTheFullPage() throws Exception {
        when(query.list(any(), any(), any())).thenReturn(pageOf());

        var result = mvc.perform(get(BASE).header("HX-Request", "true").header("HX-History-Restore-Request", "true")
                .principal(WebFixtures.admin())).andReturn();

        assertThat(page(result).list().rows()).isEmpty();
    }

    @Test
    void aDeniedListShowsTheForbiddenPage() throws Exception {
        when(query.list(any(), any(), any())).thenThrow(new ProfileAccessDeniedException("x", null));

        var result = mvc.perform(get(BASE).principal(WebFixtures.ownerUser())).andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(403);
        var page = page(result);
        assertThat(page.kind()).isEqualTo(UserProfilePage.Kind.ERROR);
        ErrorView error = page.error();
        assertThat(error.title()).isEqualTo("Not allowed");
        assertThat(error.backUrl()).isEqualTo(BASE + "/me");
    }

    // ---- me ----

    @Test
    void meRedirectsToTheOwnProfile() throws Exception {
        when(query.findOwn(any())).thenReturn(Optional.of(WebFixtures.owner()));

        var result = mvc.perform(get(BASE + "/me").principal(WebFixtures.ownerUser())).andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(303);
        assertThat(result.getResponse().getRedirectedUrl()).isEqualTo(BASE + "/" + OWNER_ID);
    }

    @Test
    void meWithoutProfileGoesToTheLogin() throws Exception {
        when(query.findOwn(any())).thenReturn(Optional.empty());

        var result = mvc.perform(get(BASE + "/me")).andReturn();

        assertThat(result.getResponse().getRedirectedUrl())
                .isEqualTo("/admin/oauth2/authorization/sso?returnTo=%2Fuser-profile%2Fme");
        var caller = ArgumentCaptor.forClass(SecurityCaller.class);
        verify(query).findOwn(caller.capture());
        assertThat(caller.getValue().isAnonymous()).isTrue();
    }

    // ---- detail ----

    @Test
    void theOwnerSeesTheDataTheConnectionsAndTheTabs() throws Exception {
        UserProfile own = WebFixtures.owner().toBuilder().driveThruRpgApiKey("secret-key").discordId("123456789012345678")
                .build();
        when(query.get(eq(OWNER_ID), any())).thenReturn(own);

        var result = mvc.perform(get(BASE + "/" + OWNER_ID).param("tab", "api-keys")
                .principal(WebFixtures.ownerUser())).andReturn();

        var page = page(result);
        assertThat(page.kind()).isEqualTo(UserProfilePage.Kind.DETAIL);
        assertThat(page.title()).isEqualTo("Name owner");
        DetailView view = page.detail();
        assertThat(view.tabs()).extracting(Tab::id)
                .containsExactly("details", "connections", "api-keys", "factions", "cookies", "history");
        assertThat(view.active("api-keys")).isTrue();
        assertThat(view.active("details")).isFalse();
        assertThat(view.tabs()).filteredOn(tab -> tab.id().equals("factions")).singleElement()
                .satisfies(tab -> {
                    assertThat(tab.label()).isEqualTo("Factions");
                    assertThat(tab.url()).isEqualTo(BASE + "/" + OWNER_ID + "/tabs/factions");
                });
        assertThat(view.tabs()).filteredOn(tab -> tab.id().equals("cookies")).singleElement()
                .satisfies(tab -> {
                    assertThat(tab.label()).isEqualTo("Cookie settings");
                    assertThat(tab.url()).startsWith("/torg/cookies/settings?returnTo=").endsWith("%3Ftab%3Dcookies");
                });
        assertThat(view.editUrl()).isEqualTo(BASE + "/" + OWNER_ID + "/edit");
        assertThat(view.roleForm()).isNull();
        assertThat(view.admin()).isNull();
        assertThat(view.closeOwn()).isEqualTo(BASE + "/" + OWNER_ID + "/close");
        assertThat(view.listUrl()).isNull();
        assertThat(view.discord().linked()).isTrue();
        assertThat(view.discord().issueAction()).isEqualTo(BASE + "/" + OWNER_ID + "/discord/code");
        assertThat(view.discord().unlinkAction()).isEqualTo(BASE + "/" + OWNER_ID + "/discord/delete");
        assertThat(view.driveThru().stored()).isTrue();
        assertThat(view.driveThru().setAction()).isNotNull();
        assertThat(view.driveThru().removeAction()).isNotNull();
        assertThat(view.facts()).extracting(UserProfileViewModels.Fact::label)
                .contains("Email address", "Time zone", "pronouns").doesNotContain("Issuer", "tier");
    }

    @Test
    void theAdminSeesTheIdentityTheRoleFormAndTheLifecycle() throws Exception {
        when(query.get(eq(OTHER_ID), any())).thenReturn(WebFixtures.other(EDITOR));

        var result = mvc.perform(get(BASE + "/" + OTHER_ID).param("tab", "unknown")
                .principal(WebFixtures.admin())).andReturn();

        DetailView view = page(result).detail();
        assertThat(view.active("details")).isTrue();
        assertThat(view.tabs()).extracting(Tab::id).contains("api-keys").doesNotContain("cookies");
        assertThat(view.facts()).extracting(UserProfileViewModels.Fact::label).contains("Issuer", "Subject", "tier");
        assertThat(view.roleForm().fixed()).extracting(UserProfileViewModels.RoleChoice::value)
                .containsExactly(Fixtures.ADMIN, Fixtures.CHIEF);
        assertThat(view.roleForm().families()).singleElement().satisfies(family -> {
            assertThat(family.label()).isEqualTo("Editors");
            assertThat(family.roles()).extracting(UserProfileViewModels.RoleChoice::value).containsExactly(EDITOR);
        });
        assertThat(view.roleForm().reloadAction()).isEqualTo(BASE + "/" + OTHER_ID + "/roles/reload");
        assertThat(view.admin().lockAction()).isNotNull();
        assertThat(view.admin().unlockAction()).isNull();
        assertThat(view.admin().closeAction()).isNotNull();
        assertThat(view.admin().restoreAction()).isNull();
        assertThat(view.admin().holdAction()).isEqualTo(BASE + "/" + OTHER_ID + "/retention-hold?hold=true");
        assertThat(view.admin().releaseAction()).isNull();
        assertThat(view.closeOwn()).isNull();
        assertThat(view.discord().issueAction()).isNull();
        assertThat(view.discord().unlinkAction()).isNull();
        assertThat(view.driveThru().setAction()).isNull();
        assertThat(view.listUrl()).isEqualTo(BASE);
    }

    @Test
    void theAdminUnlocksALockedAndRestoresAClosedProfile() throws Exception {
        when(query.get(eq(OTHER_ID), any())).thenReturn(WebFixtures.other().toBuilder().locked(NOW)
                .closedAt(NOW).purgeAfter(NOW.plusSeconds(10)).retentionHold(true).build());

        DetailView view = page(mvc.perform(get(BASE + "/" + OTHER_ID).principal(WebFixtures.admin())).andReturn())
                .detail();

        assertThat(view.admin().lockAction()).isNull();
        assertThat(view.admin().unlockAction()).isEqualTo(BASE + "/" + OTHER_ID + "/unlock");
        assertThat(view.admin().closeAction()).isNull();
        assertThat(view.admin().restoreAction()).isEqualTo(BASE + "/" + OTHER_ID + "/restore");
        assertThat(view.admin().holdAction()).isNull();
        assertThat(view.admin().releaseAction()).isEqualTo(BASE + "/" + OTHER_ID + "/retention-hold?hold=false");
        assertThat(view.facts()).extracting(UserProfileViewModels.Fact::value).contains("Closed");
    }

    @Test
    void theChiefEditorSeesTheLeanViewWithTheEditorRoles() throws Exception {
        when(query.get(eq(OTHER_ID), any())).thenReturn(WebFixtures.other(EDITOR).toBuilder().locked(NOW).build());

        DetailView view = page(mvc.perform(get(BASE + "/" + OTHER_ID).principal(WebFixtures.chief())).andReturn())
                .detail();

        assertThat(view.tabs()).extracting(Tab::id).containsExactly("details");
        assertThat(view.editUrl()).isNull();
        assertThat(view.discord()).isNull();
        assertThat(view.driveThru()).isNull();
        assertThat(view.admin()).isNull();
        assertThat(view.facts()).extracting(UserProfileViewModels.Fact::label)
                .containsExactly("Name", "User name", "Status");
        assertThat(view.facts()).extracting(UserProfileViewModels.Fact::value).contains("Locked");
        assertThat(view.roleForm().fixed()).isEmpty();
        assertThat(view.roleForm().families()).hasSize(1);
        assertThat(view.roleForm().reloadAction()).isNull();
        assertThat(view.roleForm().changesRoles()).isTrue();
        assertThat(view.listUrl()).isEqualTo(BASE);
    }

    @Test
    void aHiddenProfileAnswersNotFound() throws Exception {
        when(query.get(eq(OTHER_ID), any())).thenThrow(new ProfileNotFoundException(OTHER_ID));

        var result = mvc.perform(get(BASE + "/" + OTHER_ID).principal(WebFixtures.ownerUser())).andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(404);
        assertThat(page(result).error().title()).isEqualTo("Not found");
    }

    @Test
    void anHtmxErrorIsAFragment() throws Exception {
        when(query.history(eq(OTHER_ID), any(), any())).thenThrow(new ProfileNotFoundException(OTHER_ID));

        var result = mvc.perform(get(BASE + "/" + OTHER_ID + "/history").header("HX-Request", "true")
                .principal(WebFixtures.ownerUser())).andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(404);
        assertThat(result.getModelAndView().getViewName()).isEqualTo("torg/user-profile/error");
        assertThat(result.getModelAndView().getModel()).containsKeys("view", "t");
    }

    // ---- edit ----

    @Test
    void theOwnerOpensTheEditForm() throws Exception {
        when(query.get(eq(OWNER_ID), any())).thenReturn(WebFixtures.owner());

        var page = page(mvc.perform(get(BASE + "/" + OWNER_ID + "/edit").principal(WebFixtures.ownerUser()))
                .andReturn());

        assertThat(page.kind()).isEqualTo(UserProfilePage.Kind.FORM);
        FormView view = page.form();
        assertThat(view.name()).isEqualTo("Name owner");
        assertThat(view.attributes()).extracting(UserProfileViewModels.AttributeField::name)
                .containsExactly("pronouns");
        assertThat(view.zones()).filteredOn(UserProfileViewModels.Option::selected)
                .extracting(UserProfileViewModels.Option::value).containsExactly("Europe/Berlin");
    }

    @Test
    void theLeanViewerGetsNoEditForm() throws Exception {
        when(query.get(eq(OTHER_ID), any())).thenReturn(WebFixtures.other());

        var result = mvc.perform(get(BASE + "/" + OTHER_ID + "/edit").principal(WebFixtures.chief())).andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(404);
    }

    @Test
    void savingTheFormChangesTheProfile() throws Exception {
        when(query.get(eq(OWNER_ID), any())).thenReturn(WebFixtures.owner());

        var result = mvc.perform(post(BASE + "/" + OWNER_ID + "/edit").param("name", "New")
                .param("publiclyVisible", "true").param("timeZone", "Europe/Paris")
                .param("attribute.pronouns", "she").principal(WebFixtures.ownerUser())).andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(303);
        assertThat(result.getResponse().getRedirectedUrl()).isEqualTo(BASE + "/" + OWNER_ID);
        var changes = ArgumentCaptor.forClass(UserProfileChanges.class);
        verify(command).update(eq(OWNER_ID), changes.capture(), any());
        assertThat(changes.getValue()).isEqualTo(new UserProfileChanges("New", true, "Europe/Paris",
                java.util.Map.of("pronouns", "she")));
    }

    @Test
    void anInvalidFormShowsTheErrorsAndTheInput() throws Exception {
        when(query.get(eq(OWNER_ID), any())).thenReturn(WebFixtures.owner());
        when(command.update(eq(OWNER_ID), any(), any())).thenThrow(new InvalidProfileException(List.of(
                Violation.of("name", Violation.REQUIRED), Violation.of("timeZone", Violation.TIME_ZONE),
                Violation.of("pronouns", Violation.LENGTH, 0, 40))));

        var result = mvc.perform(post(BASE + "/" + OWNER_ID + "/edit").param("name", "")
                .param("_publiclyVisible", "on").param("attribute.pronouns", "x".repeat(50)).principal(WebFixtures.ownerUser())).andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(422);
        FormView view = page(result).form();
        assertThat(view.nameInvalid()).isTrue();
        assertThat(view.zoneInvalid()).isTrue();
        assertThat(view.publiclyVisible()).isFalse();
        assertThat(view.attributes().getFirst().invalid()).isTrue();
        assertThat(view.attributes().getFirst().value()).hasSize(50);
        assertThat(view.errors()).containsExactly("Name is required.", "Time zone is no known time zone.",
                "pronouns must have between 0 and 40 characters.");
        var changes = ArgumentCaptor.forClass(UserProfileChanges.class);
        verify(command).update(eq(OWNER_ID), changes.capture(), any());
        assertThat(changes.getValue().timeZone()).isNull();
    }

    // ---- connections ----

    @Test
    void theOwnerStoresAndRemovesTheDriveThruRpgKey() throws Exception {
        var stored = mvc.perform(post(BASE + "/" + OWNER_ID + "/drivethrurpg-key").param("key", "dtrpg")
                .principal(WebFixtures.ownerUser())).andReturn();
        var removed = mvc.perform(post(BASE + "/" + OWNER_ID + "/drivethrurpg-key/delete")
                .principal(WebFixtures.ownerUser())).andReturn();

        assertThat(stored.getResponse().getRedirectedUrl()).isEqualTo(BASE + "/" + OWNER_ID + "?tab=connections");
        assertThat(removed.getResponse().getRedirectedUrl()).isEqualTo(BASE + "/" + OWNER_ID + "?tab=connections");
        verify(command).setDriveThruRpgApiKey(eq(OWNER_ID), eq("dtrpg"), any());
        verify(command).removeDriveThruRpgApiKey(eq(OWNER_ID), any());
    }

    @Test
    void anInvalidDriveThruRpgKeyShowsTheConnectionsWithTheError() throws Exception {
        when(command.setDriveThruRpgApiKey(eq(OWNER_ID), anyString(), any())).thenThrow(new InvalidProfileException(
                List.of(Violation.of("driveThruRpgApiKey", Violation.REQUIRED))));
        when(query.get(eq(OWNER_ID), any())).thenReturn(WebFixtures.owner());

        var result = mvc.perform(post(BASE + "/" + OWNER_ID + "/drivethrurpg-key")
                .principal(WebFixtures.ownerUser())).andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(422);
        DetailView view = page(result).detail();
        assertThat(view.active("connections")).isTrue();
        assertThat(view.errors()).containsExactly("DriveThruRPG API key is required.");
        assertThat(view.driveThru().removeAction()).isNull();
    }

    @Test
    void theOwnerGetsTheDiscordCodeOnce() throws Exception {
        when(discord.issueCode(eq(OWNER_ID), any())).thenReturn(new IssuedLinkCode("12345678",
                Instant.parse("2026-12-24T12:10:00Z")));
        when(query.get(eq(OWNER_ID), any())).thenReturn(WebFixtures.owner());

        var result = mvc.perform(post(BASE + "/" + OWNER_ID + "/discord/code").principal(WebFixtures.ownerUser()))
                .andReturn();

        assertThat(result.getResponse().getHeader("Cache-Control")).isEqualTo("no-store");
        DetailView view = page(result).detail();
        assertThat(view.active("connections")).isTrue();
        assertThat(view.discord().code()).isEqualTo("12345678");
        assertThat(view.discord().instruction()).isEqualTo("Send /link 12345678 to the bot to link your Discord "
                + "account.");
        assertThat(view.discord().codeExpires()).contains("1:10");
        assertThat(view.discord().linked()).isFalse();
    }

    @Test
    void theDiscordLinkIsRemoved() throws Exception {
        var result = mvc.perform(post(BASE + "/" + OWNER_ID + "/discord/delete").principal(WebFixtures.ownerUser()))
                .andReturn();

        assertThat(result.getResponse().getRedirectedUrl()).isEqualTo(BASE + "/" + OWNER_ID + "?tab=connections");
        verify(discord).unlink(eq(OWNER_ID), any());
    }

    // ---- roles ----

    @Test
    void theChiefEditorKeepsTheOtherRolesAndGrantsANewScope() throws Exception {
        when(query.get(eq(OTHER_ID), any())).thenReturn(WebFixtures.other(Fixtures.ADMIN, EDITOR));

        var result = mvc.perform(post(BASE + "/" + OTHER_ID + "/roles")
                .param("shownRoles", EDITOR).param("scope-editors", " SYN2 ").principal(WebFixtures.chief())).andReturn();

        assertThat(result.getResponse().getRedirectedUrl()).isEqualTo(BASE + "/" + OTHER_ID);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Set<String>> roles = ArgumentCaptor.forClass(Set.class);
        verify(command).changeRoles(eq(OTHER_ID), roles.capture(), any());
        assertThat(roles.getValue()).containsExactlyInAnyOrder(Fixtures.ADMIN, "editors/SYN2");
    }

    @Test
    void theAdminSetsTheCheckedRoles() throws Exception {
        when(query.get(eq(OTHER_ID), any())).thenReturn(WebFixtures.other(EDITOR));

        mvc.perform(post(BASE + "/" + OTHER_ID + "/roles").param("roles", Fixtures.CHIEF, EDITOR)
                .param("scope-editors", " ").principal(WebFixtures.admin())).andReturn();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Set<String>> roles = ArgumentCaptor.forClass(Set.class);
        verify(command).changeRoles(eq(OTHER_ID), roles.capture(), any());
        assertThat(roles.getValue()).containsExactlyInAnyOrder(Fixtures.CHIEF, EDITOR);
    }

    /** Somebody else revoked a role and granted another one while the form was open: only the own change counts. */
    @Test
    void anOpenRoleFormBringsNoRevokedRoleBackAndRemovesNoGrantedOne() throws Exception {
        when(query.get(eq(OTHER_ID), any())).thenReturn(WebFixtures.other("editors/SYN2", EDITOR));

        mvc.perform(post(BASE + "/" + OTHER_ID + "/roles").param("shownRoles", Fixtures.ADMIN, EDITOR)
                .param("roles", Fixtures.ADMIN, Fixtures.CHIEF).principal(WebFixtures.admin())).andReturn();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Set<String>> roles = ArgumentCaptor.forClass(Set.class);
        verify(command).changeRoles(eq(OTHER_ID), roles.capture(), any());
        assertThat(roles.getValue()).containsExactlyInAnyOrder("editors/SYN2", Fixtures.CHIEF);
    }

    @Test
    void aRefusedRoleChangeShowsTheDetailsWithTheError() throws Exception {
        when(query.get(eq(ADMIN_ID), any())).thenReturn(WebFixtures.profile(ADMIN_ID, "admin", Fixtures.ADMIN));
        when(command.changeRoles(eq(ADMIN_ID), any(), any())).thenThrow(new InvalidProfileException(List.of(
                Violation.of("roles", Violation.OWN_ROLE_PROTECTED, Fixtures.ADMIN))));

        var result = mvc.perform(post(BASE + "/" + ADMIN_ID + "/roles").principal(WebFixtures.admin())).andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(422);
        DetailView view = page(result).detail();
        assertThat(view.errors()).containsExactly("Roles: you cannot remove the role admin from your own profile.");
        assertThat(view.admin()).isNull();
    }

    @Test
    void theAdminReloadsTheRoles() throws Exception {
        var result = mvc.perform(post(BASE + "/" + OTHER_ID + "/roles/reload").principal(WebFixtures.admin()))
                .andReturn();

        assertThat(result.getResponse().getRedirectedUrl()).isEqualTo(BASE + "/" + OTHER_ID);
        verify(command).reloadRoles(eq(OTHER_ID), any());
    }

    @Test
    void anUnreachableIdentityProviderShowsItsErrorPage() throws Exception {
        when(command.reloadRoles(eq(OTHER_ID), any())).thenThrow(new IdentityProviderUnavailableException("down",
                null));

        var result = mvc.perform(post(BASE + "/" + OTHER_ID + "/roles/reload").principal(WebFixtures.admin()))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(503);
        assertThat(page(result).error().title()).isEqualTo("Identity provider unavailable");
    }

    // ---- lifecycle ----

    @Test
    void theAdminLocksUnlocksAndRestores() throws Exception {
        for (String action : List.of("lock", "unlock", "restore")) {
            var result = mvc.perform(post(BASE + "/" + OTHER_ID + "/" + action).principal(WebFixtures.admin()))
                    .andReturn();
            assertThat(result.getResponse().getRedirectedUrl()).isEqualTo(BASE + "/" + OTHER_ID);
        }
        verify(command).lock(eq(OTHER_ID), any());
        verify(command).unlock(eq(OTHER_ID), any());
        verify(command).restore(eq(OTHER_ID), any());
    }

    @Test
    void aConcurrentChangeShowsItsErrorPage() throws Exception {
        when(command.lock(eq(OTHER_ID), any())).thenThrow(new ConcurrentChangeException(OTHER_ID, 1L, 2L));

        var result = mvc.perform(post(BASE + "/" + OTHER_ID + "/lock").principal(WebFixtures.admin())).andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(409);
        assertThat(page(result).error().message()).contains("changed while you edited it");
    }

    @Test
    void theAdminClosesTheAccountOfAnotherUser() throws Exception {
        var result = mvc.perform(post(BASE + "/" + OTHER_ID + "/close").principal(WebFixtures.admin())).andReturn();

        assertThat(result.getResponse().getRedirectedUrl()).isEqualTo(BASE + "/" + OTHER_ID);
        var caller = ArgumentCaptor.forClass(SecurityCaller.class);
        verify(lifecycle).close(eq(OTHER_ID), caller.capture());
        assertThat(caller.getValue().profileId()).isEqualTo(ADMIN_ID);
    }

    @Test
    void theOwnerClosesTheOwnAccount() throws Exception {
        var result = mvc.perform(post(BASE + "/" + OWNER_ID + "/close").principal(WebFixtures.ownerUser()))
                .andReturn();

        assertThat(result.getResponse().getRedirectedUrl()).isEqualTo(BASE + "/" + OWNER_ID);
        verify(lifecycle).close(eq(OWNER_ID), any(SecurityCaller.class));
    }

    @Test
    void theAdminSetsAndReleasesTheRetentionHold() throws Exception {
        for (String hold : List.of("true", "false")) {
            var result = mvc.perform(post(BASE + "/" + OTHER_ID + "/retention-hold").param("hold", hold)
                    .principal(WebFixtures.admin())).andReturn();
            assertThat(result.getResponse().getRedirectedUrl()).isEqualTo(BASE + "/" + OTHER_ID);
        }
        verify(lifecycle).setRetentionHold(eq(OTHER_ID), eq(true), any(SecurityCaller.class));
        verify(lifecycle).setRetentionHold(eq(OTHER_ID), eq(false), any(SecurityCaller.class));
    }

    @Test
    void aRefusedRetentionHoldShowsTheForbiddenPage() throws Exception {
        when(lifecycle.setRetentionHold(eq(OTHER_ID), eq(true), any(SecurityCaller.class)))
                .thenThrow(new ProfileAccessDeniedException("admin", OTHER_ID));

        var result = mvc.perform(post(BASE + "/" + OTHER_ID + "/retention-hold").param("hold", "true")
                .principal(WebFixtures.ownerUser())).andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    void aClosedOwnProfileOffersNoCloseButton() throws Exception {
        when(query.get(eq(OWNER_ID), any())).thenReturn(WebFixtures.owner().toBuilder().closedAt(NOW)
                .purgeAfter(NOW.plusSeconds(10)).build());

        DetailView view = page(mvc.perform(get(BASE + "/" + OWNER_ID).principal(WebFixtures.ownerUser()))
                .andReturn()).detail();

        assertThat(view.closeOwn()).isNull();
    }

    @Test
    void aRefusedCloseShowsTheForbiddenPage() throws Exception {
        when(lifecycle.close(eq(ADMIN_ID), any(SecurityCaller.class)))
                .thenThrow(new ProfileAccessDeniedException("admin", ADMIN_ID));

        var own = mvc.perform(post(BASE + "/" + ADMIN_ID + "/close").principal(WebFixtures.admin())).andReturn();

        assertThat(own.getResponse().getStatus()).isEqualTo(403);
        assertThat(page(own).error().title()).isEqualTo("Not allowed");
    }

    // ---- tabs ----

    @Test
    void theHistoryTabIsAFragment() throws Exception {
        when(query.history(eq(OWNER_ID), any(), any())).thenReturn(new Page<>(List.of(
                new ProfileHistoryEvent(UUID.randomUUID(), OWNER_ID, ADMIN_ID, ProfileHistoryType.LOCKED, null, NOW),
                new ProfileHistoryEvent(UUID.randomUUID(), OWNER_ID, OWNER_ID, ProfileHistoryType.MODIFIED,
                        "changed: name", NOW)), 0, 20, 2));

        var result = mvc.perform(get(BASE + "/" + OWNER_ID + "/history").param("page", "-3")
                .principal(WebFixtures.ownerUser())).andReturn();

        assertThat(result.getModelAndView().getViewName()).isEqualTo("torg/history/history");
        HistoryView view = (HistoryView) result.getModelAndView().getModel().get("view");
        assertThat(view.rows()).extracting(HistoryRow::type)
                .containsExactly("Profile locked", "Profile changed");
        assertThat(view.rows()).extracting(HistoryRow::author).containsExactly("by another user", null);
        assertThat(view.paging().newer()).isNull();
        assertThat(view.paging().older()).isNull();
    }

    @Test
    void theTabOfAnExtensionRendersItsTemplate() throws Exception {
        when(query.get(eq(OWNER_ID), any())).thenReturn(WebFixtures.owner());

        var result = mvc.perform(get(BASE + "/" + OWNER_ID + "/tabs/factions").principal(WebFixtures.ownerUser()))
                .andReturn();

        assertThat(result.getModelAndView().getViewName()).isEqualTo("app/profileFactions");
        var context = (UserProfileViewModels.FragmentContext) result.getModelAndView().getModel().get("context");
        assertThat(context.owner()).isTrue();
        assertThat(context.admin()).isFalse();
        assertThat(context.active()).isTrue();
        assertThat(context.profileUrl()).isEqualTo(BASE + "/" + OWNER_ID);
    }

    @Test
    void anUnknownExtensionTabAnswersNotFound() throws Exception {
        when(query.get(eq(OWNER_ID), any())).thenReturn(WebFixtures.owner());

        var result = mvc.perform(get(BASE + "/" + OWNER_ID + "/tabs/unknown").principal(WebFixtures.ownerUser()))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(404);
    }

    @Test
    void withoutLeanListTheChiefEditorSeesNoListUrl() throws Exception {
        setUp(false);
        Authentication chief = WebFixtures.chief();
        when(query.get(eq(OTHER_ID), any())).thenReturn(WebFixtures.other());

        DetailView view = page(mvc.perform(get(BASE + "/" + OTHER_ID).principal(chief)).andReturn()).detail();

        assertThat(view.listUrl()).isNull();
    }

    @Test
    void aBlankTimeZoneKeepsTheStoredZone() throws Exception {
        when(query.get(eq(OWNER_ID), any())).thenReturn(WebFixtures.owner());

        mvc.perform(post(BASE + "/" + OWNER_ID + "/edit").param("name", "N").param("timeZone", " ")
                .principal(WebFixtures.ownerUser())).andReturn();

        var changes = ArgumentCaptor.forClass(UserProfileChanges.class);
        verify(command).update(eq(OWNER_ID), changes.capture(), any());
        assertThat(changes.getValue().timeZone()).isNull();
    }
}
