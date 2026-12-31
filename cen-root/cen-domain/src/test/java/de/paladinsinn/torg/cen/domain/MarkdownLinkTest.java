/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A Markdown link with a text from a user (ADR-065, ADR-071): the text stays on one line and cannot end the link early.
 */
class MarkdownLinkTest {
    @Test
    void theTextIsEscapedAndTheAddressCannotEndTheLink() {
        assertThat(MarkdownLink.of(" a [b]\\\nc ", " https://example.org/x(1) "))
                .isEqualTo("[a \\[b\\]\\\\ c](https://example.org/x%281%29)");
        assertThat(MarkdownLink.of(" ", "https://example.org")).isEqualTo("[https://example.org](https://example.org)");
        assertThat(MarkdownLink.of(null, "https://example.org")).isEqualTo("[https://example.org](https://example.org)");
    }
}
