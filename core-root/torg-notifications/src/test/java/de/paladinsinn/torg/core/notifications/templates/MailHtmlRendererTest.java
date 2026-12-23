/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.templates;

import de.paladinsinn.torg.core.notifications.api.SenderProfile;
import org.junit.jupiter.api.Test;

import java.util.Locale;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** The HTML part: sanitised Markdown in the escaping JTE frame, without tracking or remote images. */
class MailHtmlRendererTest {
    private final MailHtmlRenderer renderer = new MailHtmlRenderer(
            new NotificationTemplateEngines(MailHtmlRendererTest.class.getClassLoader()).frames());

    private static SenderProfile sender(String name, String footer) {
        return new SenderProfile("faction-a", name, "noreply@example.org", null, "#336699", footer, null, null, null,
                null);
    }

    @Test
    void wrapsTheSanitisedBodyInTheFrame() {
        var message = MarkdownMessage.parse(TextRendererTest.RICH, new LinkPolicy(Set.of("dcis.example.org")));
        var html = renderer.render(message, Locale.forLanguageTag("en-GB"), "Subject <x>",
                sender("Faction <A>", "Footer & co"));

        assertThat(html).contains("<html lang=\"en-GB\" dir=\"ltr\">", "<title>Subject &lt;x&gt;</title>",
                "Faction &lt;A&gt;", "border-top:6px solid #336699", "<h1>Title <em>one</em></h1>",
                "<ol start=\"3\">", "<th align=\"center\">Bee</th>",
                "<a href=\"https://dcis.example.org/a%28b%29\" rel=\"noopener noreferrer\">ok</a>",
                "&lt;div onclick&#61;&#34;x&#34;&gt;block&lt;/div&gt;", "Footer &amp; co", "role=\"presentation\"");
        assertThat(html).doesNotContain("<img", "evil.example.net/\"", "javascript:", "<div onclick", "<span>");
    }

    @Test
    void writesRightToLeftLanguagesAndLeavesOutAMissingFooter() {
        var message = MarkdownMessage.parse("# Subject", new LinkPolicy(Set.of()));
        var html = renderer.render(message, Locale.forLanguageTag("ar"), "Subject", sender("Faction A", null));

        assertThat(html).contains("<html lang=\"ar\" dir=\"rtl\">").doesNotContain("border-top:1px");
    }

    @Test
    void thePolicyRemovesScriptsFormsStylesAndEventAttributes() {
        assertThat(MailHtmlRenderer.POLICY.sanitize("<p style=\"x\" onclick=\"y\">a</p><script>b</script>"
                + "<form><input></form><a href=\"javascript:c\">d</a><img src=\"https://example.org/t.png\">"))
                .isEqualTo("<p>a</p>d");
    }
}
