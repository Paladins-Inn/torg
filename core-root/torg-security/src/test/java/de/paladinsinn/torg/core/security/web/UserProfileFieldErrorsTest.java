/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyCommand;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyQuery;
import de.paladinsinn.torg.core.security.application.port.in.DiscordLink;
import de.paladinsinn.torg.core.security.application.port.in.InvalidApiKeyException;
import de.paladinsinn.torg.core.security.application.port.in.InvalidProfileException;
import de.paladinsinn.torg.core.security.application.port.in.Page;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.persistence.history.web.HistoryView;
import de.paladinsinn.torg.core.security.domain.HistoryVisibility;
import de.paladinsinn.torg.core.security.domain.Violation;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import gg.jte.resolve.DirectoryCodeResolver;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

import static de.paladinsinn.torg.core.security.web.WebFixtures.EN;
import static de.paladinsinn.torg.core.security.web.WebFixtures.OWNER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * The errors at the fields of the shared profile pages (concept accessability.adoc, A11Y-16): the error summary links
 * to the fields, and hints and errors are named with {@code aria-describedby}.
 */
class UserProfileFieldErrorsTest {
    private static final String PROFILE = "/user-profile/" + OWNER_ID;
    private static TemplateEngine engine;

    private final UserProfileQuery query = mock(UserProfileQuery.class);
    private final UserProfileCommand command = mock(UserProfileCommand.class);

    @BeforeAll
    static void createEngine() {
        engine = TemplateEngine.create(new DirectoryCodeResolver(Path.of("src", "main", "resources", "torg-jte")),
                Path.of("target", "jte-user-profile-field-errors-test-classes"), ContentType.Html,
                UserProfileFieldErrorsTest.class.getClassLoader());
    }

    private static String render(final String template, final Map<String, Object> parameters) {
        var output = new StringOutput();
        engine.render(template, parameters, output);
        return output.toString();
    }

    private static String page(final MvcResult result) {
        assertThat(result.getResponse().getStatus()).isEqualTo(422);
        return render("torg/user-profile/standalone.jte", Map.of("page",
                result.getModelAndView().getModel().get(UserProfilePage.MODEL)));
    }

    private MvcResult send(final String path) throws Exception {
        WebFixtures.answerAttributes(query, true);
        when(query.get(eq(OWNER_ID), any())).thenReturn(WebFixtures.owner());
        var controller = new UserProfilePagesController(query, command, mock(DiscordLink.class),
                mock(AccountLifecycle.class), WebFixtures.access(true),
                new SecurityCallerFactory(WebFixtures.catalogue()), WebFixtures.views(true), WebFixtures.settings());
        return MockMvcBuilders.standaloneSetup(controller).build()
                .perform(post(PROFILE + path).principal(WebFixtures.ownerUser())).andReturn();
    }

    private static InvalidProfileException invalid(final String... fields) {
        return new InvalidProfileException(Arrays.stream(fields)
                .map(field -> Violation.of(field, Violation.REQUIRED)).toList());
    }

    @Test
    void theFormOfTheProfileNamesTheErrorsAtItsFields() throws Exception {
        when(command.update(any(), any(), any())).thenThrow(invalid("name", "timeZone",
                "preferredNotificationChannel", "pronouns", "email"));

        String html = page(send("/edit"));

        assertThat(html).contains(
                "<a class=\"alert-link\" href=\"#torg-up-name\" data-torg-error-field=\"torg-up-name\">Name is required.</a>",
                "href=\"#torg-up-time-zone\"", "href=\"#torg-up-channel\"",
                "href=\"#torg-up-attribute-pronouns\"",
                "aria-invalid=\"true\" aria-describedby=\"torg-up-name-hint torg-up-name-error\"",
                "id=\"torg-up-name-error\">Name is required.</div>",
                "aria-describedby=\"torg-up-time-zone-hint torg-up-time-zone-error\"",
                "aria-describedby=\"torg-up-channel-hint torg-up-channel-error\"",
                "aria-describedby=\"torg-up-channel-error\"", "id=\"torg-up-channel-error\"");
        // The email address has no input in the form: its message stays plain text.
        assertThat(html).doesNotContain("href=\"#torg-up-attribute-email\"");
    }

    @Test
    void aRefusedKeyIsNamedAtItsInputAndARefusedRoleIsPlainText() throws Exception {
        doThrow(invalid("driveThruRpgApiKey")).when(command).setDriveThruRpgApiKey(any(), any(), any());
        when(command.changeRoles(any(), any(), any())).thenThrow(invalid("roles"));

        assertThat(page(send("/drivethrurpg-key"))).contains("href=\"#torg-up-drivethru-key\"",
                "aria-describedby=\"torg-up-drivethru-hint torg-up-drivethru-key-error\"",
                "id=\"torg-up-drivethru-key-error\"");
        assertThat(page(send("/roles"))).contains("id=\"torg-up-errors\"").doesNotContain("data-torg-error-field");
    }

    @Test
    void aRefusedHistoryEntryIsNamedAtItsInputs() throws Exception {
        when(query.manualHistoryVisibilities(any(), any())).thenReturn(EnumSet.allOf(HistoryVisibility.class));
        when(query.history(any(), any(), any())).thenReturn(new Page<>(List.of(), 0, 20, 0));
        doThrow(invalid("visibility", "data")).when(command).addHistoryEntry(any(), any(), any(), any());

        String html = HistoryFragment.render((HistoryView) send("/history").getModelAndView().getModel()
                .get("view"));

        assertThat(html).contains("href=\"#torg-up-history-add-type\"", "href=\"#torg-up-history-add-data\"",
                "aria-describedby=\"torg-up-history-add-type-error\"",
                "aria-describedby=\"torg-up-history-add-data-error\"");
    }

    @Test
    void theFormOfAnApiKeyNamesTheErrorsAtItsFields() throws Exception {
        ApiKeyQuery keys = mock(ApiKeyQuery.class);
        ApiKeyCommand keyCommand = mock(ApiKeyCommand.class);
        when(keys.lifetime()).thenReturn(WebFixtures.lifetime());
        when(query.get(eq(OWNER_ID), any())).thenReturn(WebFixtures.owner());
        when(keyCommand.create(any(), any(), any())).thenThrow(new InvalidApiKeyException(List.of(
                Violation.of("description", Violation.REQUIRED), Violation.of("roles", Violation.ROLE_NOT_HELD, "x"),
                Violation.of("expires", Violation.REQUIRED), Violation.of("owner", Violation.REQUIRED))));
        var controller = new UserProfileApiKeyPagesController(keys, keyCommand, query, WebFixtures.access(true),
                new SecurityCallerFactory(WebFixtures.catalogue()), WebFixtures.views(true), WebFixtures.settings(),
                WebFixtures.time());

        String html = page(MockMvcBuilders.standaloneSetup(controller).build()
                .perform(post(PROFILE + "/api-keys").principal(WebFixtures.ownerUser())).andReturn());

        assertThat(html).contains("href=\"#torg-up-ak-description\"", "href=\"#torg-up-ak-roles\"",
                "href=\"#torg-up-ak-expires\"",
                "aria-describedby=\"torg-up-ak-description-hint torg-up-ak-description-error\"",
                "aria-describedby=\"torg-up-ak-roles-hint torg-up-ak-roles-error\"",
                "aria-describedby=\"torg-up-ak-expires-hint torg-up-ak-expires-error\"")
                .doesNotContain("href=\"#torg-up-ak-owner\"");
    }

    @Test
    void aFieldWithoutErrorsNamesOnlyItsHint() {
        var errors = UserProfileFieldErrors.ofProfile(List.of("name", "name"), List.of("One.", "Two."));

        assertThat(errors.text("torg-up-name")).isEqualTo("One. Two.");
        assertThat(errors.text("torg-up-time-zone")).isNull();
        assertThat(errors.describedBy("torg-up-time-zone", "hint")).isEqualTo("hint");
        assertThat(errors.describedBy("torg-up-time-zone", null)).isNull();
        assertThat(new UserProfilePage("t", UserProfilePage.Kind.ERROR, "v", EN).fieldErrors().links()).isEmpty();
    }
}
