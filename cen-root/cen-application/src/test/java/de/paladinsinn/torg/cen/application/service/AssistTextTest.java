/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceRef;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The checks of an answer of the AI service and the placeholders of the operatives (ADR-071).
 */
class AssistTextTest {
    @Test
    void everyWayToLinkOrShowAnAddressCounts() {
        assertThat(AssistText.addresses("""
                [a](https://a.example.org "t") <https://b.example.org> https://c.example.org/x
                image:00000000-0000-0000-0000-000000000001
                [ref]: https://d.example.org
                <a href="https://e.example.org">e</a> <img src='https://f.example.org/f.png'>
                <mailto:syn@example.org>
                """)).containsExactly("https://a.example.org", "https://b.example.org", "https://c.example.org/x",
                "image:00000000-0000-0000-0000-000000000001", "https://d.example.org", "https://e.example.org",
                "https://f.example.org/f.png", "mailto:syn@example.org");
        assertThat(AssistText.linksOnly("[a](https://a.example.org)", List.of("https://a.example.org"))).isTrue();
        assertThat(AssistText.linksOnly("[a](https://z.example.org)", List.of("https://a.example.org"))).isFalse();
    }

    @Test
    void aLongTextIsCutAtTheBestBoundary() {
        assertThat(AssistText.fit("short", 10)).isEqualTo("short");
        assertThat(AssistText.fit("one\n\ntwo three", 12)).isEqualTo("one");
        assertThat(AssistText.fit("one\ntwo three", 10)).isEqualTo("one");
        assertThat(AssistText.fit("one two three", 10)).isEqualTo("one two");
        assertThat(AssistText.fit("onetwothree", 5)).isEqualTo("onetw");
    }

    @Test
    void theSameOperativeWithTheSameNameHasOnePlaceholder() {
        OperativePlaceholders placeholders = new OperativePlaceholders();
        SourceRef first = new SourceRef(SourceKind.OPERATIVE, new UUID(0, 1));
        SourceRef second = new SourceRef(SourceKind.OPERATIVE, new UUID(0, 2));

        assertThat(placeholders.add(first, "SYN A", "https://dcis.example.org/operative/1")).isEqualTo("{{op1}}");
        assertThat(placeholders.add(second, "SYN B", "https://dcis.example.org/operative/2")).isEqualTo("{{op2}}");
        assertThat(placeholders.add(first, "SYN Alias", "https://dcis.example.org/operative/1")).isEqualTo("{{op3}}");
        assertThat(placeholders.add(second, "SYN B", "https://dcis.example.org/operative/2")).isEqualTo("{{op2}}");
        assertThat(placeholders.restore("{{op1}} and {{op3}}", false)).isEqualTo("SYN A and SYN Alias");
        assertThat(placeholders.protect("[x](https://codex.example.org/x) ![i](image:1)"))
                .isEqualTo("[x](https://codex.example.org/x) ![i](image:1)");
        assertThatThrownBy(() -> placeholders.restore("{{op4}}", true)).isInstanceOf(IllegalArgumentException.class);
        assertThat(OperativePlaceholders.hasPlaceholder("SYN")).isFalse();
    }
}
