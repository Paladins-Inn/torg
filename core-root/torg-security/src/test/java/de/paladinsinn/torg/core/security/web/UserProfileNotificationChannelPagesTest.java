/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.domain.NotificationChannelPreference;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.domain.Violation;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.ChannelChoice;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.Fact;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.FormView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.Option;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import gg.jte.resolve.DirectoryCodeResolver;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static de.paladinsinn.torg.core.security.web.WebFixtures.EN;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The preferred notification channel on the shared profile pages (ADR-055, ADR-064): a radio group in the edit form
 * for the owner and the admin, a fact on the detail page, and a note if the chosen channel has no address.
 */
class UserProfileNotificationChannelPagesTest {
    private static final String DISCORD_ID = "123456789012345678";
    private static TemplateEngine engine;

    @BeforeAll
    static void createEngine() {
        engine = TemplateEngine.create(new DirectoryCodeResolver(Path.of("src", "main", "resources", "torg-jte")),
                Path.of("target", "jte-user-profile-channel-test-classes"), ContentType.Html,
                UserProfileNotificationChannelPagesTest.class.getClassLoader());
    }

    private static String render(final FormView view) {
        var output = new StringOutput();
        engine.render("torg/user-profile/form.jte", Map.of("view", view, "t", EN), output);
        return output.toString();
    }

    private static FormView form(final UserProfile profile, final UserProfileViews.ProfileFormInput input,
                                 final List<Violation> violations, final boolean channel) {
        return WebFixtures.views(true).form(new MockHttpServletRequest(), profile, EN, input, violations, List.of(),
                channel);
    }

    private static List<String> selected(final ChannelChoice choice) {
        return choice.options().stream().filter(Option::selected).map(Option::value).toList();
    }

    @Test
    void theFormOffersNoPreferenceDiscordAndEmailAndMarksTheStoredValue() {
        UserProfile profile = WebFixtures.owner().toBuilder().discordId(DISCORD_ID)
                .preferredNotificationChannel(NotificationChannelPreference.EMAIL).build();

        ChannelChoice choice = form(profile, null, List.of(), true).channel();

        assertThat(choice.options()).extracting(Option::value).containsExactly("none", "discord", "email");
        assertThat(choice.options()).extracting(Option::label).containsExactly(
                "No preference (Discord if linked, otherwise email)", "Discord", "Email");
        assertThat(selected(choice)).containsExactly("email");
        assertThat(choice.invalid()).isFalse();
        assertThat(choice.warning()).isNull();
        assertThat(selected(form(WebFixtures.owner(), null, List.of(), true).channel())).containsExactly("none");
        assertThat(form(profile.toBuilder().preferredNotificationChannel(NotificationChannelPreference.DISCORD)
                .build(), null, List.of(), true).channel().warning()).isNull();
    }

    @Test
    void theFormWarnsIfTheChosenChannelHasNoAddress() {
        UserProfile withoutDiscord = WebFixtures.owner().toBuilder()
                .preferredNotificationChannel(NotificationChannelPreference.DISCORD).build();
        UserProfile withoutEmail = WebFixtures.owner().toBuilder().email(null).discordId(DISCORD_ID)
                .preferredNotificationChannel(NotificationChannelPreference.EMAIL).build();
        UserProfile withoutAddress = WebFixtures.owner().toBuilder().email(null).build();

        assertThat(form(withoutDiscord, null, List.of(), true).channel().warning())
                .isEqualTo("No Discord account is linked: notifications go by email.");
        assertThat(form(withoutEmail, null, List.of(), true).channel().warning())
                .isEqualTo("No email address is stored: notifications go by Discord.");
        assertThat(form(withoutAddress, null, List.of(), true).channel().warning()).startsWith("Neither");
    }

    @Test
    void theFormKeepsTheEnteredValueAndMarksAnInvalidOne() {
        var entered = new UserProfileViews.ProfileFormInput(3L, "n", false, "UTC", Map.of(), "discord");
        var unknown = new UserProfileViews.ProfileFormInput(3L, "n", false, "UTC", Map.of(), "pigeon");
        var blank = new UserProfileViews.ProfileFormInput(3L, "n", false, "UTC", Map.of(), " ");

        assertThat(selected(form(WebFixtures.owner(), entered, List.of(), true).channel()))
                .containsExactly("discord");
        ChannelChoice invalid = form(WebFixtures.owner(), unknown,
                List.of(Violation.of("preferredNotificationChannel", Violation.NOT_ALLOWED, "discord, email, none")),
                true).channel();
        assertThat(selected(invalid)).isEmpty();
        assertThat(invalid.invalid()).isTrue();
        assertThat(invalid.warning()).isNull();
        assertThat(selected(form(WebFixtures.owner(), blank, List.of(), true).channel())).containsExactly("none");
    }

    @Test
    void aViewerWhoMayNotChangeTheChannelGetsNoChoice() {
        assertThat(form(WebFixtures.owner(), null, List.of(), false).channel()).isNull();
        assertThat(render(form(WebFixtures.owner(), null, List.of(), false)))
                .doesNotContain("preferredNotificationChannel");
    }

    @Test
    void theRadioGroupIsAFieldsetWithALegendAndWorksWithoutJavaScript() {
        UserProfile profile = WebFixtures.owner().toBuilder()
                .preferredNotificationChannel(NotificationChannelPreference.DISCORD).build();

        String html = render(form(profile, null, List.of(), true));

        assertThat(html).contains("<fieldset", "<legend", "Preferred notification channel",
                "type=\"radio\"", "name=\"preferredNotificationChannel\"", "value=\"discord\"",
                "for=\"torg-up-channel-email\"", "torg-up-channel-hint torg-up-channel-warning",
                "No Discord account is linked");
        assertThat(html).containsPattern("value=\"discord\"\\s+checked");
        String invalid = render(form(WebFixtures.owner(), new UserProfileViews.ProfileFormInput(3L, "n", false,
                "UTC", Map.of(), "pigeon"), List.of(Violation.of("preferredNotificationChannel",
                Violation.NOT_ALLOWED, "x")), true));
        assertThat(invalid).contains("form-check-input is-invalid").doesNotContain("torg-up-channel-warning");
    }

    @Test
    void theDetailShowsTheChannelToTheOwnerAndTheAdminOnly() {
        var views = WebFixtures.views(true);
        var owner = new SecurityCaller(WebFixtures.OWNER_ID, WebFixtures.ISSUER, "owner", Set.of());
        var stranger = new SecurityCaller(WebFixtures.CHIEF_ID, WebFixtures.ISSUER, "chief", Set.of("chief-editor"));
        UserProfile profile = WebFixtures.owner().toBuilder()
                .preferredNotificationChannel(NotificationChannelPreference.DISCORD).build();

        var byOwner = views.detail(new MockHttpServletRequest(), profile, owner, EN, null, List.of(), null, Map.of());
        var byStranger = views.detail(new MockHttpServletRequest(), profile, stranger, EN, null, List.of(), null,
                Map.of());

        assertThat(byOwner.facts()).extracting(Fact::label).contains("Preferred notification channel");
        assertThat(byOwner.facts()).extracting(Fact::value)
                .contains("Discord (No Discord account is linked: notifications go by email.)");
        assertThat(byStranger.facts()).extracting(Fact::label).doesNotContain("Preferred notification channel");
        var linked = views.detail(new MockHttpServletRequest(), WebFixtures.owner(), owner, EN, null, List.of(),
                null, Map.of());
        assertThat(linked.facts()).extracting(Fact::value)
                .contains("No preference (Discord if linked, otherwise email)");
    }

    @Test
    void everyLanguageHasTheTexts() {
        for (Locale locale : List.of(Locale.ENGLISH, Locale.GERMAN, Locale.FRENCH, Locale.forLanguageTag("es"))) {
            UserProfileTexts t = UserProfileTexts.forLocale(locale);
            for (String key : List.of("user-profile.field.preferredNotificationChannel",
                    "user-profile.notification-channel.none", "user-profile.notification-channel.discord",
                    "user-profile.notification-channel.email", "user-profile.notification-channel.hint",
                    "user-profile.notification-channel.warning.discord",
                    "user-profile.notification-channel.warning.email",
                    "user-profile.notification-channel.warning.none",
                    "user-profile.notification-channel.with-warning")) {
                assertThat(t.has(key)).as("%s in %s", key, locale).isTrue();
            }
        }
    }
}
