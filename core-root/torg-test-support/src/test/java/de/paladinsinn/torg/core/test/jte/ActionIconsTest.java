/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.test.jte;

import de.paladinsinn.torg.core.test.jte.ActionIcons.Exemption;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The check of the icons of the actions in JTE sources (ADR-020), on synthetic templates. */
class ActionIconsTest {
    private static final String ICON = "<i class=\"bi bi-trash me-1\" aria-hidden=\"true\"></i>";

    @TempDir
    private Path directory;

    private List<String> check(final String source, final Exemption... exemptions) throws IOException {
        Files.createDirectories(directory.resolve("syn"));
        Files.writeString(directory.resolve("syn/page.jte"), source);
        return ActionIcons.problems(directory, exemptions);
    }

    @Test
    void anActionWithoutAnIconIsReportedWithItsLine() throws IOException {
        assertThat(check("<p>\n<button type=\"submit\">\n  Save</button>\n<a class=\"btn btn-link\" href=\"/x\">Go</a></p>"))
                .containsExactly("syn/page.jte:2: action without an icon: <button type=\"submit\"> Save</button>",
                        "syn/page.jte:4: action without an icon: <a class=\"btn btn-link\" href=\"/x\">Go</a>");
    }

    @Test
    void aLongActionIsShortened() throws IOException {
        assertThat(check("<button>" + "x".repeat(200) + "</button>")).singleElement().asString()
                .endsWith("<button>" + "x".repeat(92) + "…");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "<button>" + ICON + "Delete</button>",
        "<BUTTON>" + ICON + "Delete</BUTTON>",
        "<a class='btn'>" + ICON + "Delete</a>",
        "<a class=btn>" + ICON + "Delete</a>",
        "<a class=btn href=/x>" + ICON + "Delete</a>",
        "<button><i class=\"bi ${view.icon()} me-1\" aria-hidden=\"true\"></i>Open</button>",
        "<button><i class=\"${view.create() ? \"bi bi-plus-lg\" : \"bi bi-pencil\"}\" aria-hidden=\"true\"></i>Open</button>",
        "<button><i class=\"${icon}\" aria-hidden=\"true\"></i>Open</button>",
        "<button>@if(icon != null)<i class=\"bi ${icon}\" aria-hidden=\"true\"></i>@endif${label}</button>",
        "<button disabled=\"${a > b}\" @if(x < y)hidden@endif title=\"${t.text(\"a > \\\" b\")}\">" + ICON + "Delete</button>",
        "<a href=\"/x\">A text link is no action</a>",
        "<a>No class</a>"
    })
    void anActionWithAnIconAndATextLinkAreFine(final String source) throws IOException {
        assertThat(check(source)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "<button class=\"btn-close\"></button>",
        "<button class=\"nav-link${tab.active() ? \" active\" : \"\"}\">Tab</button>",
        "<button role=\"tab\">Tab</button>",
        "<button data-bs-toggle=\"tab\">Tab</button>",
        "<button data-bs-toggle=\"pill\">Tab</button>",
        "<button class=\"page-link\">2</button>",
        "<button data-bs-toggle=\"collapse\">More</button>",
        "<button data-bs-toggle=\"dropdown\">More</button>",
        "<button data-bs-toggle=\"offcanvas\">Menu</button>",
        "<button aria-expanded=\"false\">More</button>",
        "<button aria-pressed=\"false\">16:9</button>",
        "<button aria-checked=\"false\">16:9</button>",
        "<button aria-selected=\"false\">16:9</button>",
        "<a class=\"btn\" aria-current=\"${tiles ? \"page\" : null}\">Tiles</a>"
    })
    void aControlThatIsNoActionNeedsNoIcon(final String source) throws IOException {
        assertThat(check(source)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "<button data-bs-toggle=\"modal\">Delete</button>",
        "<button>Delete</button>" + ICON,
        ICON + "<button>Delete</button>",
        "<button><i>Delete</i></button>",
        "<button><span class=\"bi\">Delete</span></button>",
        "<button>Not closed",
        "@if(a < b)<button>Delete</button>@endif",
        "@template.syn.box(text = \"it's (\", quote = '\"', content = @`<p>${x}</p><button>Delete</button>`)",
        "@param gg.jte.Content content = @`<button>Delete</button>`"
    })
    void anActionWithoutAnIconIsFoundEverywhere(final String source) throws IOException {
        assertThat(check(source)).singleElement().asString().contains("action without an icon: <button");
    }

    @Test
    void theIconOfANestedButtonOfAnotherKindCounts() throws IOException {
        assertThat(check("<button><button>" + ICON + "</button></button><button>x</button>")).hasSize(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "<%-- <button>Delete</button> <i class=\"bi\"></i> --%>",
        "<!-- <button>Delete</button> -->",
        "<script>const x = '<button>Delete</button>';</script>",
        "<style>a < b</style>",
        "<script>'<button>Delete</button>'",
        "@import java.util.List<button>\n@param java.util.Map<String, List<String>> x = Map.of(\"<button>\", y)",
        "!{Map<String, String> x = Map.of(\"a\", \"<button>\");}",
        "@if(f(\"<button>\", g(1)) && x)y@endif ${new @Nullable Object[] {}}",
        "$unsafe{\"<button>\"}",
        "1 < 2, name@example.org, @, and </ >",
        "<br/>"
    })
    void codeCommentsAndScriptsHoldNoTags(final String source) throws IOException {
        assertThat(check(source)).isEmpty();
    }

    @Test
    void aCommentKeepsTheNumbersOfTheLines() throws IOException {
        assertThat(check("<%-- a\nb --%>\n<button>x</button>")).singleElement().asString().startsWith("syn/page.jte:3: ");
    }

    @Test
    void anIconIsHiddenOrAnImageWithAName() throws IOException {
        assertThat(check("<i class=\"bi bi-x\" aria-hidden=\"true\"></i><i class=\"bi bi-x\" role=\"img\" aria-label=\"X\"></i>"
                + "<i>emphasis</i>")).isEmpty();
        assertThat(check("<i class=\"bi bi-x\"></i>\n<i class=\"bi ${x}\" aria-hidden=\"false\"></i>\n"
                + "<i class=\"bi bi-x\" role=\"img\"></i>")).containsExactly(
                "syn/page.jte:1: icon without aria-hidden=\"true\": <i class=\"bi bi-x\">",
                "syn/page.jte:2: icon without aria-hidden=\"true\": <i class=\"bi ${x}\" aria-hidden=\"false\">",
                "syn/page.jte:3: icon without aria-hidden=\"true\": <i class=\"bi bi-x\" role=\"img\">");
    }

    @Test
    void anExemptionCoversItsActionOnly() throws IOException {
        String source = "<button data-aspect=\"1\">1:1</button><button>Save</button>";
        var aspect = new Exemption("syn/page.jte", "data-aspect", "a choice of a value");

        assertThat(check(source, aspect)).singleElement().asString().contains("<button>Save</button>");
        assertThat(check(source, aspect, new Exemption("syn/page.jte", "Save", "synthetic"))).isEmpty();
    }

    @Test
    void anExemptionThatCoversNothingIsAProblem() throws IOException {
        assertThat(check("<button>" + ICON + "Save</button>", new Exemption("syn/page.jte", "Save", "outdated"),
                new Exemption("syn/other.jte", "Save", "wrong file"))).containsExactly(
                "syn/page.jte: the exemption covers no action without an icon: Save",
                "syn/other.jte: the exemption covers no action without an icon: Save");
        assertThat(check("<button>Save</button>", new Exemption("syn/other.jte", "Save", "wrong file"))).hasSize(2);
    }

    @Test
    void anExemptionNeedsATextAndAReason() {
        assertThatIllegalArgumentException().isThrownBy(() -> new Exemption("a.jte", " ", "reason"));
        assertThatIllegalArgumentException().isThrownBy(() -> new Exemption("a.jte", "text", ""));
    }

    @Test
    void aDirectoryWithoutTemplatesIsAProblem() throws IOException {
        Files.writeString(directory.resolve("readme.txt"), "<button>x</button>");

        assertThat(ActionIcons.problems(directory)).containsExactly(directory + ": no templates found");
        Path missing = directory.resolve("missing");
        assertThatThrownBy(() -> ActionIcons.problems(missing)).isInstanceOf(UncheckedIOException.class);
    }

    @Test
    void aTemplateThatCannotBeReadIsAnError() throws IOException {
        Files.createDirectory(directory.resolve("directory.jte"));

        assertThatThrownBy(() -> ActionIcons.problems(directory)).isInstanceOf(UncheckedIOException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"\n${a", "\n${\"a}", "\n${\"a\\", "\n<button class=\"a", "\n<button class", "\n@if(a", "\n${@`a"})
    void anUnfinishedTemplateIsAnErrorWithItsLine(final String source) {
        assertThatThrownBy(() -> check(source)).isInstanceOf(IllegalStateException.class)
                .hasMessage("syn/page.jte:2: unfinished code or tag");
    }
}
