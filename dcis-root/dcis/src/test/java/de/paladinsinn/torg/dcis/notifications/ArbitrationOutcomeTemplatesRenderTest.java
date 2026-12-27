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
 * The message templates for a concluded and a deleted arbitration (ADR-055, ADR-060) in every language of the DCIS
 * (English, German, French, and Spanish), for the party and for the preceding judge, as email and as Discord message.
 */
class ArbitrationOutcomeTemplatesRenderTest {
    private static final SenderProfile SENDER = new SenderProfile("dcis", "DCIS", "dcis@example.org", null, null,
            null, null, null, null, null);
    private static final NotificationLink LINK = new NotificationLink("https://dcis.example.org/arbitrations/1");
    private static final Locale[] LOCALES = {Locale.UK, Locale.GERMAN, Locale.FRENCH, Locale.forLanguageTag("es-ES")};

    private final JteTemplateRenderer renderer = renderer();

    private static JteTemplateRenderer renderer() {
        var messages = new ResourceBundleMessageSource();
        messages.setBasenames("i18n/messages", "i18n/catalog");
        messages.setDefaultEncoding("UTF-8");
        messages.setFallbackToSystemLocale(false);
        var engines = new NotificationTemplateEngines(ArbitrationOutcomeTemplatesRenderTest.class.getClassLoader());
        var packageName = new TorgNotificationsProperties.Templates().getPackageName();
        return new JteTemplateRenderer(engines.precompiled(packageName),
                new MessageLocalizer(messages, new TorgI18nProperties()), new LinkPolicy(Set.of("dcis.example.org")),
                new MailHtmlRenderer(engines.frames()));
    }

    private RenderedNotification email(final String template, final Locale locale, final TemplateModel model) {
        return renderer.render(template, locale, model, OutputFormat.EMAIL, SENDER);
    }

    private String text(final String template, final Locale locale, final TemplateModel model) {
        return email(template, locale, model).body(BodyType.PLAIN_TEXT).orElseThrow();
    }

    @Test
    void theConcludedMessageForTheJudgeNamesNoPartyRole() {
        var model = new ArbitrationTemplates.Concluded("Syn case", ArbitrationTemplates.ROLE_JUDGE, LINK);

        assertThat(text(ArbitrationTemplates.CONCLUDED, Locale.UK, model))
                .contains("The judgment of the arbitration \"Syn case\", which you preside over, has been recorded.")
                .contains("Open the arbitration (https://dcis.example.org/arbitrations/1)")
                .doesNotContain("party");
        assertThat(text(ArbitrationTemplates.CONCLUDED, Locale.GERMAN, model))
                .contains("Das Urteil des Schiedsverfahrens \"Syn case\", in dem Sie vorsitzen, wurde festgehalten.");
        assertThat(text(ArbitrationTemplates.CONCLUDED, Locale.FRENCH, model))
                .contains("Le jugement de l'arbitrage \"Syn case\", que vous présidez, a été enregistré.");
        assertThat(text(ArbitrationTemplates.CONCLUDED, Locale.forLanguageTag("es"), model))
                .contains("Se ha registrado la sentencia del arbitraje \"Syn case\", que presides.");
    }

    @Test
    void theDeletedMessageForAPartyNamesTheRoleAndHasNoLink() {
        var model = new ArbitrationTemplates.Deleted("Syn case", "claimant");

        var english = email(ArbitrationTemplates.DELETED, Locale.UK, model);
        assertThat(english.subject()).isEqualTo("Arbitration Syn case deleted");
        assertThat(english.body(BodyType.PLAIN_TEXT).orElseThrow())
                .contains("The arbitration \"Syn case\" has been deleted.").contains("with the role: Claimant.")
                .doesNotContain("https://").doesNotContain("Open the arbitration");
        assertThat(english.body(BodyType.HTML).orElseThrow()).doesNotContain("href=");

        var german = email(ArbitrationTemplates.DELETED, Locale.GERMAN, model);
        assertThat(german.subject()).isEqualTo("Schiedsverfahren Syn case gelöscht");
        assertThat(german.body(BodyType.PLAIN_TEXT).orElseThrow())
                .contains("Das Schiedsverfahren \"Syn case\" wurde gelöscht.").contains("Rolle: Antragsteller.");

        var french = email(ArbitrationTemplates.DELETED, Locale.FRENCH, model);
        assertThat(french.subject()).isEqualTo("Arbitrage Syn case supprimé");
        assertThat(french.body(BodyType.PLAIN_TEXT).orElseThrow())
                .contains("L'arbitrage \"Syn case\" a été supprimé.").contains("rôle : Demandeur.");

        var spanish = email(ArbitrationTemplates.DELETED, Locale.forLanguageTag("es"), model);
        assertThat(spanish.subject()).isEqualTo("Arbitraje Syn case eliminado");
        assertThat(spanish.body(BodyType.PLAIN_TEXT).orElseThrow())
                .contains("Se ha eliminado el arbitraje \"Syn case\".").contains("papel: Demandante.");
    }

    @Test
    void theDeletedMessageForTheJudgeNamesNoPartyRole() {
        var model = new ArbitrationTemplates.Deleted("Syn case", ArbitrationTemplates.ROLE_JUDGE);

        assertThat(text(ArbitrationTemplates.DELETED, Locale.UK, model))
                .contains("The arbitration \"Syn case\", which you preside over, has been deleted.")
                .doesNotContain("party");
        assertThat(text(ArbitrationTemplates.DELETED, Locale.GERMAN, model))
                .contains("Das Schiedsverfahren \"Syn case\", in dem Sie vorsitzen, wurde gelöscht.");
        assertThat(text(ArbitrationTemplates.DELETED, Locale.FRENCH, model))
                .contains("L'arbitrage \"Syn case\", que vous présidez, a été supprimé.");
        assertThat(text(ArbitrationTemplates.DELETED, Locale.forLanguageTag("es"), model))
                .contains("Se ha eliminado el arbitraje \"Syn case\", que presides.");
    }

    @Test
    void bothMessagesRenderForDiscordInEveryLanguageForEveryRole() {
        for (Locale locale : LOCALES) {
            for (String role : new String[]{"claimant", "respondent", ArbitrationTemplates.ROLE_JUDGE}) {
                var concluded = renderer.render(ArbitrationTemplates.CONCLUDED, locale,
                        new ArbitrationTemplates.Concluded("Syn case", role, null), OutputFormat.DISCORD, SENDER);
                var deleted = renderer.render(ArbitrationTemplates.DELETED, locale,
                        new ArbitrationTemplates.Deleted("Syn case", role), OutputFormat.DISCORD, SENDER);
                for (var rendered : new RenderedNotification[]{concluded, deleted}) {
                    assertThat(rendered.subject()).as(locale + " " + role).isNotBlank().contains("Syn case");
                    assertThat(rendered.bodies()).isNotEmpty();
                    assertThat(rendered.bodies().getFirst().content()).contains("Syn case").doesNotContain("https://");
                }
            }
        }
    }

    @Test
    void aHostileArbitrationNameStaysText() {
        var model = new ArbitrationTemplates.Deleted("<script>alert(1)</script> [x](javascript:alert(1))", "claimant");

        var rendered = email(ArbitrationTemplates.DELETED, Locale.UK, model);

        assertThat(rendered.body(BodyType.HTML).orElseThrow()).doesNotContain("<script")
                .doesNotContain("href=\"javascript").contains("&lt;script&gt;");
    }
}
