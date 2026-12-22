/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.templates;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Every value is escaped for CommonMark; the template text is not. */
class MarkdownEscapingOutputTest {
    @Test
    void escapesEveryAsciiPunctuationCharacterAndFlattensWhitespace() {
        assertThat(MarkdownEscapingOutput.escape("**a** [b](c) <d> @e `f` #g\r\n\n    h\u0000i\t "))
                .isEqualTo("\\*\\*a\\*\\* \\[b\\]\\(c\\) \\<d\\> \\@e \\`f\\` \\#g hi ");
        var punctuation = "!\"#$%&'()*+,-./:;<=>?@[\\]^_`{|}~";
        assertThat(MarkdownEscapingOutput.escape(punctuation)).isEqualTo(punctuation.replaceAll("(.)", "\\\\$1"));
        assertThat(MarkdownEscapingOutput.escape("Ünïcode 09 AZ az")).isEqualTo("Ünïcode 09 AZ az");
    }

    @Test
    void writesTemplateTextUnchangedAndEveryValueTypeEscaped() {
        var output = new MarkdownEscapingOutput();
        output.writeContent("# Title ");
        output.writeContent("xx*yy", 2, 3);
        output.writeUserContent("*");
        output.writeUserContent((String) null);
        output.writeUserContent(Thread.State.NEW);
        output.writeUserContent((Enum<?>) null);
        output.writeUserContent(true);
        output.writeUserContent((byte) -1);
        output.writeUserContent((short) -2);
        output.writeUserContent(-3);
        output.writeUserContent(-4L);
        output.writeUserContent(-5.5f);
        output.writeUserContent(-6.5);
        output.writeUnsafeContent("<b>");
        assertThat(output).hasToString("# Title *\\*NEWtrue\\-1\\-2\\-3\\-4\\-5\\.5\\-6\\.5\\<b\\>");
    }
}
