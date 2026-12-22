/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.templates;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MarkdownMessageTest {
    private static final LinkPolicy POLICY = new LinkPolicy(Set.of("dcis.example.org"));

    @Test
    void needsALevelOneHeadingFirst() {
        assertThatThrownBy(() -> MarkdownMessage.parse("Text", POLICY)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MarkdownMessage.parse("## Title", POLICY))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MarkdownMessage.parse("", POLICY)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void splitsSubjectAndBody() {
        var message = MarkdownMessage.parse("# Subject\n\nOne\n\nTwo", POLICY);
        assertThat(TextRenderer.PLAIN.inline(message.title())).isEqualTo("Subject");
        assertThat(TextRenderer.PLAIN.blocks(message.body())).containsExactly("One", "Two");
        assertThat(MarkdownMessage.parse("# Subject", POLICY).body()).isEmpty();
    }

    @Test
    void removesForbiddenLinksAndAllImagesAlsoInsideLinksAndEmptyLinks() {
        var message = MarkdownMessage.parse("# S\n\n[![a\\\\b](https://dcis.example.org/i.png)](https://evil.example.net/) "
                + "[](https://evil.example.net/) ![][img] [ok](https://dcis.example.org/)\n\n"
                + "[img]: https://dcis.example.org/i.png", POLICY);
        assertThat(TextRenderer.PLAIN.blocks(message.body())).containsExactly("a\\b   ok (https://dcis.example.org/)");
    }
}
