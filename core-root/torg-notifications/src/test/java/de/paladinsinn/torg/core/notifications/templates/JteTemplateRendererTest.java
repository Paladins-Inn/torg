/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.templates;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.notifications.api.BodyType;
import de.paladinsinn.torg.core.notifications.api.NotificationLink;
import de.paladinsinn.torg.core.notifications.api.OutputFormat;
import de.paladinsinn.torg.core.notifications.api.SenderProfile;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;

import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The template pipeline with JTE: fixed outputs per locale and hostile values in every expression type (U1 of
 * ADR-055). The message templates are compiled at runtime from {@code src/test/resources/notifications-jte}.
 */
class JteTemplateRendererTest {
    static final String HOSTILE = "**bold** <script>alert(1)</script> [link](javascript:alert(1)) @everyone @here "
            + "<@123> _u_ ~~s~~ \n# heading\r\n\n    code\n> quote";
    private static final SenderProfile SENDER = new SenderProfile("faction-a", "Faction A", "noreply@example.org",
            null, null, null, null, null, null, null);
    private static final TestModels.Welcome WELCOME = new TestModels.Welcome("Jane Doe", "Faction A", 42,
            new NotificationLink("https://dcis.example.org/files/1"));

    static JteTemplateRenderer renderer() {
        var messages = new ResourceBundleMessageSource();
        messages.setBasename("i18n/notifications-test");
        messages.setDefaultEncoding("UTF-8");
        messages.setFallbackToSystemLocale(false);
        return new JteTemplateRenderer(NotificationTemplateEngines.runtime("notifications-jte",
                Path.of("target/jte-test-classes"), JteTemplateRendererTest.class.getClassLoader()),
                new MessageLocalizer(messages, new TorgI18nProperties()), new LinkPolicy(Set.of("dcis.example.org")),
                new MailHtmlRenderer(NotificationTemplateEngines.frames()));
    }

    private final JteTemplateRenderer renderer = renderer();

    @Test
    void rendersTheEmailInEnglish() {
        var email = renderer.render("test/welcome", Locale.US, WELCOME, OutputFormat.EMAIL, SENDER);

        assertThat(email.locale()).isEqualTo(Locale.forLanguageTag("en-GB"));
        assertThat(email.subject()).isEqualTo("Welcome to Faction A");
        assertThat(email.body(BodyType.PLAIN_TEXT)).contains(String.join("\n",
                "Welcome to Faction A",
                "====================",
                "",
                "Hello Jane Doe, your file is ready.",
                "",
                "- Jane Doe: 42",
                "- Your file (https://dcis.example.org/files/1)"));
        assertThat(email.body(BodyType.HTML).orElseThrow()).contains("<html lang=\"en-GB\" dir=\"ltr\">",
                "<h1>Welcome to Faction A</h1>", "<p>Hello Jane Doe, your file is ready.</p>",
                "<li><strong>Jane Doe</strong>: 42</li>",
                "<a href=\"https://dcis.example.org/files/1\" rel=\"noopener noreferrer\">Your file</a>");
        assertThat(email.bodies()).extracting(body -> body.type())
                .containsExactly(BodyType.PLAIN_TEXT, BodyType.HTML);
    }

    @Test
    void rendersTheDiscordMessageInGerman() {
        var discord = renderer.render("test/welcome", Locale.GERMAN, WELCOME, OutputFormat.DISCORD, SENDER);

        assertThat(discord.subject()).isEqualTo("Willkommen bei Faction A");
        assertThat(discord.bodies(BodyType.DISCORD_MARKDOWN)).containsExactly(String.join("\n",
                "# Willkommen bei Faction A",
                "",
                "Hallo Jane Doe\\, deine Akte ist bereit\\.",
                "",
                "- **Jane Doe**\\: 42",
                "- [Deine Akte](<https://dcis.example.org/files/1>)"));
        assertThat(discord.body(BodyType.DISCORD_EMBED)).contains(String.join("\n",
                "Hallo Jane Doe\\, deine Akte ist bereit\\.",
                "",
                "- **Jane Doe**\\: 42",
                "- [Deine Akte](<https://dcis.example.org/files/1>)"));
    }

    @Test
    void hostileValuesNeverChangeTheStructureInAnyExpressionType() {
        var model = new TestModels.Hostile(HOSTILE, TestModels.Level.TOP_SECRET, -1, 2L, 1.5, (short) 3, true, '*',
                (byte) 4, 0.5f, 7);
        var flat = "**bold** <script>alert(1)</script> [link](javascript:alert(1)) @everyone @here <@123> _u_ ~~s~~ "
                + "# heading code > quote";

        var email = renderer.render("test/hostile", Locale.UK, model, OutputFormat.EMAIL, SENDER);
        assertThat(email.subject()).isEqualTo(flat);
        assertThat(email.body(BodyType.PLAIN_TEXT)).contains(String.join("\n",
                flat,
                "=".repeat(flat.length()),
                "",
                flat,
                "",
                "Hello " + flat + ", your file is ready.",
                "",
                flat,
                "",
                "TOP_SECRET -1 2 1.5 3 true * 4 0.5 7"));
        var html = email.body(BodyType.HTML).orElseThrow();
        assertThat(html).doesNotContain("<script", "href=\"javascript", "<strong>bold", "<em>u", "<pre>",
                "<blockquote>").contains("&lt;script&gt;alert(1)&lt;/script&gt;");
        assertThat(html.split("<p>", -1)).hasSize(5);

        var discord = renderer.render("test/hostile", Locale.UK, model, OutputFormat.DISCORD, SENDER);
        var part = discord.body(BodyType.DISCORD_MARKDOWN).orElseThrow();
        assertThat(part).contains("\\@everyone \\@here \\<\\@123\\>", "\\*\\*bold\\*\\*", "\\_u\\_", "\\~\\~s\\~\\~",
                "\\[link\\]\\(javascript\\:alert\\(1\\)\\)", "TOP\\_SECRET \\-1 2 1\\.5 3 true \\* 4 0\\.5 7");
        assertThat(part.lines().filter(line -> !line.isEmpty())).hasSize(5);
    }

    @Test
    void failsForTemplatesThatAreUnknownBrokenOrWithoutHeading() {
        assertThatThrownBy(() -> renderer.render("test/unknown", Locale.UK, WELCOME, OutputFormat.EMAIL, SENDER))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> renderer.render("test/broken", Locale.UK, WELCOME, OutputFormat.EMAIL, SENDER))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("test/broken");
        assertThatThrownBy(() -> renderer.render("test/no-heading", Locale.UK, WELCOME, OutputFormat.EMAIL, SENDER))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("heading");
    }

    @Test
    void acceptsOnlySimpleTemplateIds() {
        assertThat(JteTemplateRenderer.templateName("dcis/invite-1_a")).isEqualTo("dcis/invite-1_a.jte");
        for (var invalid : new String[]{"../secret", "/abs", "Upper", "a.b", ""}) {
            assertThatThrownBy(() -> JteTemplateRenderer.templateName(invalid)).as(invalid)
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void precompiledEnginesFindOnlyPrecompiledTemplates() {
        var engine = NotificationTemplateEngines.precompiled("de.paladinsinn.torg.test.none",
                getClass().getClassLoader());
        assertThat(engine.hasTemplate("test/welcome.jte")).isFalse();
        assertThat(NotificationTemplateEngines.frames().hasTemplate(MailHtmlRenderer.FRAME)).isTrue();
        assertThat(MailFrame.direction(Locale.forLanguageTag("he"))).isEqualTo("rtl");
    }
}
