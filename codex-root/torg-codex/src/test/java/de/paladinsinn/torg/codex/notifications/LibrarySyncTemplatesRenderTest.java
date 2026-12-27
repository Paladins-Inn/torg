/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.notifications;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.notifications.api.BodyType;
import de.paladinsinn.torg.core.notifications.api.NotificationLink;
import de.paladinsinn.torg.core.notifications.api.OutputFormat;
import de.paladinsinn.torg.core.notifications.api.RenderedNotification;
import de.paladinsinn.torg.core.notifications.api.SenderProfile;
import de.paladinsinn.torg.core.notifications.autoconfigure.TorgNotificationsProperties;
import de.paladinsinn.torg.core.notifications.templates.JteTemplateRenderer;
import de.paladinsinn.torg.core.notifications.templates.LinkPolicy;
import de.paladinsinn.torg.core.notifications.templates.MailHtmlRenderer;
import de.paladinsinn.torg.core.notifications.templates.NotificationTemplateEngines;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticMessageSource;

import java.util.Locale;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** The precompiled message template of a failed library sync renders the English message (ADR-044, ADR-055). */
class LibrarySyncTemplatesRenderTest {
    private static final SenderProfile SENDER = new SenderProfile("codex", "Torg Codex", "codex@example.org", null,
            null, null, null, null, null, null);
    private static final NotificationLink LINK = new NotificationLink("https://codex.example.org/login");

    private final JteTemplateRenderer renderer = renderer();

    private static JteTemplateRenderer renderer() {
        var engines = new NotificationTemplateEngines(LibrarySyncTemplatesRenderTest.class.getClassLoader());
        var packageName = new TorgNotificationsProperties.Templates().getPackageName();
        return new JteTemplateRenderer(engines.precompiled(packageName),
                new MessageLocalizer(new StaticMessageSource(), new TorgI18nProperties()),
                new LinkPolicy(Set.of("codex.example.org")), new MailHtmlRenderer(engines.frames()));
    }

    private RenderedNotification render(final LibrarySyncTemplates.Failed model, final OutputFormat format) {
        return renderer.render(LibrarySyncTemplates.FAILED, Locale.UK, model, format, SENDER);
    }

    @Test
    void aFailedSyncAsksToSignInLater() {
        RenderedNotification email = render(new LibrarySyncTemplates.Failed(false, LINK), OutputFormat.EMAIL);

        assertThat(email.subject()).isEqualTo("Torg Codex: your library was not loaded");
        assertThat(email.body(BodyType.PLAIN_TEXT).orElseThrow())
                .contains("could not load your DriveThruRPG library")
                .contains("Sign in to the Torg Codex (https://codex.example.org/login)");
        assertThat(email.body(BodyType.HTML).orElseThrow()).contains("href=\"https://codex.example.org/login\"");
    }

    @Test
    void anEndedSessionAsksToSignInAgainAndWorksWithoutLink() {
        RenderedNotification discord = render(new LibrarySyncTemplates.Failed(true, null), OutputFormat.DISCORD);

        assertThat(discord.subject()).isEqualTo("Torg Codex: please sign in again");
        assertThat(discord.body(BodyType.DISCORD_MARKDOWN).orElseThrow())
                .contains("Your DriveThruRPG session ended").doesNotContain("Sign in to the Torg Codex");
    }
}
