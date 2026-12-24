/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.notifications;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.notifications.api.BodyType;
import de.paladinsinn.torg.core.notifications.api.NotificationLink;
import de.paladinsinn.torg.core.notifications.api.OutputFormat;
import de.paladinsinn.torg.core.notifications.api.RenderedNotification;
import de.paladinsinn.torg.core.notifications.api.SenderProfile;
import de.paladinsinn.torg.core.notifications.api.TemplateModel;
import de.paladinsinn.torg.core.notifications.autoconfigure.TorgNotificationsProperties;
import de.paladinsinn.torg.core.notifications.templates.JteTemplateRenderer;
import de.paladinsinn.torg.core.notifications.templates.LinkPolicy;
import de.paladinsinn.torg.core.notifications.templates.MailHtmlRenderer;
import de.paladinsinn.torg.core.notifications.templates.NotificationTemplateEngines;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;

import java.util.Locale;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The message templates of the arbitrations, precompiled by the second JTE execution of the build with
 * {@code ContentType.Plain} (ADR-055, point U2): each template renders in German and English through the
 * {@code TemplateRenderer} of {@code torg-notifications}, in the package that
 * {@code torg.notifications.templates.package-name} names.
 */
class ArbitrationTemplatesRenderTest {
    private static final SenderProfile SENDER = new SenderProfile("dcis", "DCIS", "dcis@example.org", null, null,
            null, null, null, null, null);
    private static final NotificationLink LINK = new NotificationLink("https://dcis.example.org/arbitrations/1");
    private static final String HOSTILE = "**bold** <script>alert(1)</script> @everyone [x](javascript:alert(1))";

    private final JteTemplateRenderer renderer = renderer();

    private static JteTemplateRenderer renderer() {
        var messages = new ResourceBundleMessageSource();
        messages.setBasenames("i18n/messages", "i18n/catalog");
        messages.setDefaultEncoding("UTF-8");
        messages.setFallbackToSystemLocale(false);
        var engines = new NotificationTemplateEngines(ArbitrationTemplatesRenderTest.class.getClassLoader());
        var packageName = new TorgNotificationsProperties.Templates().getPackageName();
        return new JteTemplateRenderer(engines.precompiled(packageName),
                new MessageLocalizer(messages, new TorgI18nProperties()), new LinkPolicy(Set.of("dcis.example.org")),
                new MailHtmlRenderer(engines.frames()));
    }

    private RenderedNotification email(final String template, final Locale locale, final TemplateModel model) {
        return renderer.render(template, locale, model, OutputFormat.EMAIL, SENDER);
    }

    @Test
    void theCreatedMessageRendersInEnglishAndGerman() {
        var model = new ArbitrationTemplates.Created("Syn case", "claimant", LINK);

        var english = email(ArbitrationTemplates.CREATED, Locale.UK, model);
        var german = email(ArbitrationTemplates.CREATED, Locale.GERMAN, model);

        assertThat(english.subject()).isEqualTo("Arbitration Syn case opened");
        assertThat(english.body(BodyType.PLAIN_TEXT).orElseThrow())
                .contains("An arbitration called \"Syn case\" has been opened.")
                .contains("with the role: Claimant.")
                .contains("Open the arbitration (https://dcis.example.org/arbitrations/1)");
        assertThat(german.subject()).isEqualTo("Schiedsverfahren Syn case eröffnet");
        assertThat(german.body(BodyType.PLAIN_TEXT).orElseThrow()).contains("Sie sind Partei mit der Rolle: Antragsteller.")
                .contains("Schiedsverfahren öffnen");
        assertThat(english.body(BodyType.HTML).orElseThrow()).contains("href=\"https://dcis.example.org/arbitrations/1\"");
    }

    @Test
    void theConcludedMessageRendersInEnglishAndGerman() {
        var model = new ArbitrationTemplates.Concluded("Syn case", "respondent", LINK);

        assertThat(email(ArbitrationTemplates.CONCLUDED, Locale.UK, model).subject())
                .isEqualTo("Arbitration Syn case concluded");
        assertThat(email(ArbitrationTemplates.CONCLUDED, Locale.UK, model).body(BodyType.PLAIN_TEXT).orElseThrow())
                .contains("The judgment of the arbitration \"Syn case\" has been recorded.")
                .contains("Respondent");
        assertThat(email(ArbitrationTemplates.CONCLUDED, Locale.GERMAN, model).body(BodyType.PLAIN_TEXT).orElseThrow())
                .contains("Das Urteil des Schiedsverfahrens \"Syn case\" wurde festgehalten.")
                .contains("Antragsgegner");
    }

    @Test
    void theJudgeAssignedMessageNamesTheKindOfAssignment() {
        var automatic = new ArbitrationTemplates.JudgeAssigned("Syn case", true, LINK);
        var byAdmin = new ArbitrationTemplates.JudgeAssigned("Syn case", false, LINK);

        assertThat(email(ArbitrationTemplates.JUDGE_ASSIGNED, Locale.UK, automatic).body(BodyType.PLAIN_TEXT).orElseThrow())
                .contains("The DCIS assigned you as the preceding judge");
        assertThat(email(ArbitrationTemplates.JUDGE_ASSIGNED, Locale.UK, byAdmin).body(BodyType.PLAIN_TEXT).orElseThrow())
                .contains("An admin assigned you as the preceding judge");
        assertThat(email(ArbitrationTemplates.JUDGE_ASSIGNED, Locale.GERMAN, automatic).subject())
                .isEqualTo("Schiedsverfahren Syn case: Sie sind der vorsitzende Judge");
        assertThat(email(ArbitrationTemplates.JUDGE_ASSIGNED, Locale.GERMAN, byAdmin).body(BodyType.PLAIN_TEXT).orElseThrow())
                .contains("Ein Admin hat Sie als vorsitzenden Judge");
    }

    @Test
    void theWithoutJudgeMessageAsksTheAdminsToAssignOne() {
        var model = new ArbitrationTemplates.WithoutJudge("Syn case", LINK);

        assertThat(email(ArbitrationTemplates.WITHOUT_JUDGE, Locale.UK, model).subject())
                .isEqualTo("Arbitration Syn case has no judge");
        assertThat(email(ArbitrationTemplates.WITHOUT_JUDGE, Locale.UK, model).body(BodyType.PLAIN_TEXT).orElseThrow())
                .contains("Please assign a judge by hand.");
        assertThat(email(ArbitrationTemplates.WITHOUT_JUDGE, Locale.GERMAN, model).body(BodyType.PLAIN_TEXT).orElseThrow())
                .contains("Bitte weisen Sie einen Judge von Hand zu.");
    }

    @Test
    void everyTemplateRendersForDiscordAndWithoutALink() {
        TemplateModel[] models = {
                new ArbitrationTemplates.Created("Syn case", "none", null),
                new ArbitrationTemplates.JudgeAssigned("Syn case", true, null),
                new ArbitrationTemplates.WithoutJudge("Syn case", null),
                new ArbitrationTemplates.Concluded("Syn case", "other", null)};
        String[] ids = {ArbitrationTemplates.CREATED, ArbitrationTemplates.JUDGE_ASSIGNED,
                ArbitrationTemplates.WITHOUT_JUDGE, ArbitrationTemplates.CONCLUDED};

        for (int i = 0; i < ids.length; i++) {
            for (Locale locale : new Locale[]{Locale.UK, Locale.GERMAN, Locale.FRENCH, Locale.forLanguageTag("es-ES")}) {
                var discord = renderer.render(ids[i], locale, models[i], OutputFormat.DISCORD, SENDER);
                assertThat(discord.subject()).as(ids[i] + " " + locale).isNotBlank().contains("Syn case");
                assertThat(discord.bodies()).isNotEmpty();
                assertThat(discord.bodies().getFirst().content()).contains("Syn case").doesNotContain("https://");
            }
        }
    }

    @Test
    void aHostileArbitrationNameStaysText() {
        var model = new ArbitrationTemplates.Created(HOSTILE, "claimant", LINK);

        var rendered = email(ArbitrationTemplates.CREATED, Locale.UK, model);

        assertThat(rendered.body(BodyType.HTML).orElseThrow()).doesNotContain("<script").doesNotContain("href=\"javascript").contains("&lt;script&gt;")
                .doesNotContain("<strong>bold");
    }
}
