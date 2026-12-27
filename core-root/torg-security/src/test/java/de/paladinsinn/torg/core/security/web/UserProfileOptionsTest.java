/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.in.DiscordLink;
import de.paladinsinn.torg.core.security.application.port.in.InvalidProfileException;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileChanges;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.RoleCatalogue;
import de.paladinsinn.torg.core.security.domain.RolePolicy;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.domain.Violation;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.DetailView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.Fact;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.FormView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.RoleChoice;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import gg.jte.resolve.DirectoryCodeResolver;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.Authentication;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.file.Path;
import java.time.Period;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static de.paladinsinn.torg.core.security.web.WebFixtures.ADMIN_ID;
import static de.paladinsinn.torg.core.security.web.WebFixtures.EN;
import static de.paladinsinn.torg.core.security.web.WebFixtures.ISSUER;
import static de.paladinsinn.torg.core.security.web.WebFixtures.OWNER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * The options of the profile pages for an application (ADR-064): the hidden preferred notification channel and public
 * visibility, which keep their stored values, the names of the scopes of scoped roles, and the hint instead of the
 * button for an administrator, who never closes the own account.
 */
class UserProfileOptionsTest {
    private static final String EDIT = "/user-profile/" + OWNER_ID + "/edit";
    private static final String CHANNEL = "preferredNotificationChannel";
    private static final String VISIBLE = "publiclyVisible";
    private static final String MARKER = "_publiclyVisible";

    private final UserProfileQuery query = mock(UserProfileQuery.class);
    private final UserProfileCommand command = mock(UserProfileCommand.class);

    private static UserProfileWebSettings settings(final boolean channel, final boolean visibility) {
        return new UserProfileWebSettings("/user-profile", "v", "/login", "X-API-Key", "/link", 20, false, false,
                false, false, channel, visibility);
    }

    private static UserProfileViews views(final ProfileAccess access, final UserProfileWebSettings settings,
                                          final RoleScopeNames names) {
        return new UserProfileViews(access, WebFixtures.lifetime(), settings, WebFixtures.time(), List.of(),
                WebFixtures.CLOCK, null, names);
    }

    private MockMvc mvc(final UserProfileWebSettings settings) {
        ProfileAccess access = WebFixtures.access(false);
        return MockMvcBuilders.standaloneSetup(new UserProfilePagesController(query, command, mock(DiscordLink.class),
                mock(AccountLifecycle.class), access, new SecurityCallerFactory(WebFixtures.catalogue()),
                views(access, settings, RoleScopeNames.NONE), settings)).build();
    }

    private UserProfilePage page(final UserProfileWebSettings settings, final MockHttpServletRequestBuilder request,
                                 final Authentication viewer) throws Exception {
        MvcResult result = mvc(settings).perform(request.principal(viewer)).andReturn();
        assertThat(result.getModelAndView()).isNotNull();
        return (UserProfilePage) result.getModelAndView().getModel().get(UserProfilePage.MODEL);
    }

    private UserProfileChanges changes() {
        var changes = ArgumentCaptor.forClass(UserProfileChanges.class);
        verify(command).update(eq(OWNER_ID), changes.capture(), any());
        return changes.getValue();
    }

    private static String render(final String template, final Object view) {
        TemplateEngine engine = TemplateEngine.create(
                new DirectoryCodeResolver(Path.of("src", "main", "resources", "torg-jte")),
                Path.of("target", "jte-user-profile-options-test-classes"), ContentType.Html,
                UserProfileOptionsTest.class.getClassLoader());
        var output = new StringOutput();
        engine.render("torg/user-profile/" + template + ".jte", Map.of("view", view, "t", EN), output);
        return output.toString();
    }

    // ---- hidden fields ----

    @ParameterizedTest
    @CsvSource({"true, true", "true, false", "false, true", "false, false"})
    void thePagesShowOnlyTheFieldsThatTheApplicationUses(final boolean channel, final boolean visibility)
            throws Exception {
        when(query.get(eq(OWNER_ID), any())).thenReturn(WebFixtures.owner());
        UserProfileWebSettings settings = settings(channel, visibility);

        List<String> facts = page(settings, get("/user-profile/" + OWNER_ID), WebFixtures.ownerUser()).detail()
                .facts().stream().map(Fact::label).toList();
        FormView form = page(settings, get(EDIT), WebFixtures.ownerUser()).form();

        assertThat(facts.contains("Preferred notification channel")).isEqualTo(channel);
        assertThat(facts.contains("Visibility")).isEqualTo(visibility);
        assertThat(facts).contains("Email address", "Time zone");
        String html = render("form", form);
        assertThat(html.contains("name=\"" + CHANNEL + "\"")).isEqualTo(channel);
        assertThat(html.contains("name=\"" + VISIBLE + "\"")).isEqualTo(visibility);
        assertThat(html.contains("name=\"" + MARKER + "\"")).isEqualTo(visibility);
        assertThat(html).contains("name=\"name\"", "name=\"timeZone\"");
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void theFormWithoutTheHiddenFieldsKeepsTheStoredValuesAndIgnoresForgedOnes(final boolean stored)
            throws Exception {
        when(query.get(eq(OWNER_ID), any()))
                .thenReturn(WebFixtures.owner().toBuilder().publiclyVisible(stored).build());

        mvc(settings(false, false)).perform(post(EDIT).param("name", "New").param(MARKER, "on")
                .param(VISIBLE, String.valueOf(!stored)).param(CHANNEL, "email").principal(WebFixtures.ownerUser()));

        assertThat(changes()).isEqualTo(new UserProfileChanges(null, "New", stored, null, Map.of(), null));
    }

    @ParameterizedTest
    @CsvSource(nullValues = "-", value = {"true, -, -, true", "false, -, -, false", "true, -, on, false",
        "false, true, on, true", "false, true, -, true", "true, false, -, false"})
    void theCheckBoxCountsOnlyIfTheFormOfferedIt(final boolean stored, final String sent, final String marker,
                                                 final boolean expected) throws Exception {
        when(query.get(eq(OWNER_ID), any()))
                .thenReturn(WebFixtures.owner().toBuilder().publiclyVisible(stored).build());
        MockHttpServletRequestBuilder request = post(EDIT).param("name", "New").principal(WebFixtures.ownerUser());
        if (sent != null) {
            request.param(VISIBLE, sent);
        }
        if (marker != null) {
            request.param(MARKER, marker);
        }

        mvc(settings(true, true)).perform(request);

        assertThat(changes().publiclyVisible()).isEqualTo(expected);
    }

    @Test
    void aRefusedFormWithoutTheHiddenFieldsStaysWithoutThem() throws Exception {
        when(query.get(eq(OWNER_ID), any())).thenReturn(WebFixtures.owner());
        when(command.update(eq(OWNER_ID), any(), any()))
                .thenThrow(new InvalidProfileException(List.of(Violation.of("name", Violation.REQUIRED))));

        FormView form = page(settings(false, false), post(EDIT).param("name", ""), WebFixtures.ownerUser()).form();

        assertThat(form.channel()).isNull();
        assertThat(form.visibilityShown()).isFalse();
        assertThat(form.nameInvalid()).isTrue();
    }

    // ---- names of the scopes ----

    @Test
    void aScopedRoleShowsTheNameOfItsScopeElseTheScope() {
        RolePolicy policy = new RolePolicy(new RoleCatalogue(List.of(Fixtures.ADMIN, "editor"),
                Map.of("editor", "ROLE_EDITOR_"), Map.of("editor", List.of("syn-named", "syn-unnamed"))),
                Map.of(Fixtures.ADMIN, List.of("editor", "editor/*")), List.of(), Fixtures.ADMIN, List.of());
        RoleScopeNames names = (family, scope, locale) -> "editor".equals(family) && "syn-named".equals(scope)
                ? Optional.of("Syn <Named> " + locale.getLanguage()) : Optional.empty();

        DetailView view = views(new ProfileAccess(policy), settings(true, true), names).detail(
                new MockHttpServletRequest(), WebFixtures.other("editor", "editor/syn-named"),
                new SecurityCaller(ADMIN_ID, ISSUER, "admin", Set.of(Fixtures.ADMIN)), EN, null, List.of(), null,
                Map.of());

        assertThat(view.roleForm().families().getFirst().roles()).containsExactly(
                new RoleChoice("editor/syn-named", "Editor of the faction Syn <Named> en", true),
                new RoleChoice("editor/syn-unnamed", "Editor of the faction syn-unnamed", false));
        assertThat(view.roles()).containsExactlyInAnyOrder("Editor of all factions",
                "Editor of the faction Syn <Named> en");
        assertThat(render("detail", view)).contains("Syn &lt;Named", "value=\"editor/syn-named\"");
        // a role without a text of its family stays as it is
        assertThat(EN.role("unknown/syn-named", names)).isEqualTo("unknown/syn-named");
        assertThat(RoleScopeNames.NONE.nameOf("editor", "syn-named", Locale.ENGLISH)).isEmpty();
    }

    // ---- the own account ----

    private DetailView detail(final UserProfile profile, final Authentication viewer) throws Exception {
        when(query.get(eq(profile.getId()), any())).thenReturn(profile);
        return page(settings(true, true), get("/user-profile/" + profile.getId()), viewer).detail();
    }

    @Test
    void anAdministratorGetsAHintInsteadOfTheButtonToCloseTheOwnAccount() throws Exception {
        UserProfile own = WebFixtures.owner().toBuilder().id(ADMIN_ID).subject("admin").build();

        DetailView view = detail(own, WebFixtures.admin());

        assertThat(view.closeOwn()).isNull();
        assertThat(view.closeOwnHint()).startsWith("Administrators cannot close their own account")
                .contains("another administrator");
        assertThat(render("detail", view)).contains("id=\"torg-up-close-own-hint\"", view.closeOwnHint())
                .doesNotContain("torg-up-close-own-modal", "Close my account");

        DetailView closed = detail(own.close(Period.ofYears(3), WebFixtures.CLOCK), WebFixtures.admin());
        assertThat(closed.closeOwn()).isNull();
        assertThat(closed.closeOwnHint()).isNull();
    }

    @Test
    void everyOtherOwnerGetsTheButtonAndAForeignProfileShowsNeither() throws Exception {
        DetailView own = detail(WebFixtures.owner(), WebFixtures.ownerUser());
        DetailView foreign = detail(WebFixtures.other(), WebFixtures.admin());

        assertThat(own.closeOwn()).endsWith("/close");
        assertThat(own.closeOwnHint()).isNull();
        assertThat(render("detail", own)).doesNotContain("torg-up-close-own-hint");
        assertThat(foreign.closeOwn()).isNull();
        assertThat(foreign.closeOwnHint()).isNull();
        assertThat(foreign.admin().closeAction()).endsWith("/close");
    }
}
