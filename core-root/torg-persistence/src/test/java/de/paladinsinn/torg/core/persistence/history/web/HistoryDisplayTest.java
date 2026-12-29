/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence.history.web;

import de.paladinsinn.torg.core.persistence.history.ChangeKind;
import de.paladinsinn.torg.core.persistence.history.FieldChange;
import de.paladinsinn.torg.core.persistence.history.ObjectRevision;
import de.paladinsinn.torg.core.persistence.history.RevisionPage;
import de.paladinsinn.torg.core.test.i18n.ResourceBundleCompleteness;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import gg.jte.resolve.DirectoryCodeResolver;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** The shared display of a history and of its changed values (ADR-053, ADR-066), rendered from the template sources. */
class HistoryDisplayTest {
    private static final HistoryTexts EN = HistoryTexts.forLocale(Locale.ENGLISH);
    private static final UUID ACTOR = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final Instant TIME = Instant.parse("2026-12-28T10:00:00Z");
    private static final HistoryPaging ONE_PAGE = HistoryPaging.of(1, 0, page -> "?" + page);
    private static final List<HistoryOption> TYPES = List.of(new HistoryOption("", "All types", false),
            new HistoryOption("private", "private", true));

    private static TemplateEngine engine;

    @BeforeAll
    static void createEngine() {
        engine = TemplateEngine.create(new DirectoryCodeResolver(Path.of("src", "main", "resources", "torg-jte")),
                Path.of("target", "jte-history-test-classes"), ContentType.Html,
                HistoryDisplayTest.class.getClassLoader());
    }

    private static String render(final String view, final Object model) {
        StringOutput output = new StringOutput();
        engine.render(view + ".jte", Map.of("view", model), output);
        return output.toString();
    }

    private static HistoryView.HistoryViewBuilder view(final HistoryRow... rows) {
        return HistoryView.builder().id("syn-history").t(EN).url("/x/history").rows(List.of(rows)).paging(ONE_PAGE);
    }

    private static HistoryForm.HistoryFormBuilder form() {
        return HistoryForm.builder().typeName("visibility").types(TYPES).maxLength(5000);
    }

    @Test
    void theBundlesAreComplete() {
        assertThat(ResourceBundleCompleteness.problems(HistoryTexts.BUNDLE,
                List.of(Locale.GERMAN, Locale.FRENCH, Locale.of("es")), List.of())).isEmpty();
        assertThat(HistoryTexts.forLocale(Locale.GERMANY).text("history.page-of", 1, 2)).isEqualTo("Seite 1 von 2");
        assertThat(HistoryTexts.forLocale(Locale.JAPANESE).text("history.heading")).isEqualTo("History");
    }

    @Test
    void anEmptyHistoryHasNeitherControlsNorPaging() {
        assertThat(render(HistoryView.VIEW, view().build())).contains("id=\"syn-history\"", "No history entries.")
                .doesNotContain("<form", "<table", "<nav");
    }

    @Test
    void theRowsShowTheirPartsAndOpenTheirChangesOnRequest() {
        String html = render(HistoryView.VIEW, view(
                HistoryRow.builder().date("today").type("private").badge("Secret").author("SYN <Author>").deleted(true)
                        .parts(List.of(new HistoryRow.Part("from <b>", null), new HistoryRow.Part("SYN", "/up?text=SYN")))
                        .changesUrl("/x/history/7/changes").build(),
                HistoryRow.builder().date("yesterday").type("public").parts(HistoryRow.Part.plain("manual")).build(),
                HistoryRow.builder().date("before").type("public").parts(HistoryRow.Part.plain(null)).build()).build());

        assertThat(html).contains("SYN &lt;Author&gt;", "from &lt;b&gt;<a href=\"/up?text=SYN\">SYN</a>", "Secret</span>",
                        "text-decoration-line-through", ">Deleted</span>", ">none</span>", ">manual<")
                .contains("<summary>Changes<span class=\"visually-hidden\"> (today)</span></summary>",
                        "hx-get=\"/x/history/7/changes\"", "<a href=\"/x/history/7/changes\">Show the changes</a>")
                .containsOnlyOnce("<details");
    }

    @Test
    void theFilterAndTheFormAreOptional() {
        String filter = render(HistoryView.VIEW, view().filter(new HistoryFilter(TYPES, true, true)).build());
        assertThat(filter).contains("id=\"syn-history-type\"", "value=\"private\" selected",
                "id=\"syn-history-deleted\"", " checked", "id=\"syn-history-apply\"").doesNotContain("method=\"post\"");
        assertThat(render(HistoryView.VIEW, view().filter(new HistoryFilter(TYPES, false, false)).build()))
                .doesNotContain("syn-history-deleted");

        String form = render(HistoryView.VIEW, view().form(form().csrfName("_csrf").csrfToken("token-1").build())
                .build());
        assertThat(form).contains("name=\"visibility\"", "name=\"_csrf\" value=\"token-1\"", "maxlength=\"5000\"",
                "id=\"syn-history-add-data\"").doesNotContain("method=\"get\"", "aria-invalid", "role=\"alert\"");
        assertThat(render(HistoryView.VIEW, view().form(form().build()).build())).doesNotContain("type=\"hidden\"");
    }

    @Test
    void theErrorsOfARefusedEntryAreNamedAtTheirInputs() {
        HistoryForm refused = form().data("SYN \"text").errors(List.of(new HistoryForm.Error(HistoryForm.TYPE_INPUT, "Type?"),
                new HistoryForm.Error(HistoryForm.TEXT_INPUT, "Text?"), new HistoryForm.Error(HistoryForm.TEXT_INPUT, "Long?"),
                new HistoryForm.Error(null, "Refused."))).build();

        assertThat(refused.error(HistoryForm.TEXT_INPUT)).isEqualTo("Text? Long?");
        assertThat(render(HistoryView.VIEW, view().form(refused).build()))
                .contains("href=\"#syn-history-add-type\"", "href=\"#syn-history-add-data\"", "<li>Refused.</li>",
                        "aria-describedby=\"syn-history-add-type-error\"",
                        "id=\"syn-history-add-data-error\">Text? Long?", "aria-invalid=\"true\"",
                        "value=\"SYN &#34;text\"");
    }

    @Test
    void thePagingLeadsToTheOtherPagesOnly() {
        assertThat(HistoryPaging.of(1, 0, page -> "?" + page)).isEqualTo(new HistoryPaging(1, 1, null, null, null, null));
        assertThat(HistoryPaging.of(2, 3, page -> "?" + page))
                .isEqualTo(new HistoryPaging(2, 3, "?1", "?1", "?3", "?3"));

        String html = render(HistoryView.VIEW, view().paging(HistoryPaging.of(1, 2, page -> "?" + page)).build());

        assertThat(html).contains("Page 1 of 2", "id=\"syn-history-pager-next\" href=\"?2\"", "aria-label=\"Older\"",
                "id=\"syn-history-pager-last\"").doesNotContain("syn-history-pager-first");
    }

    @Test
    void theRevisionsOfAnObjectAreAHistoryWithoutFilterAndForm() {
        RevisionPage page = new RevisionPage(List.of(new ObjectRevision(9, TIME, ACTOR, ChangeKind.REMOVED),
                new ObjectRevision(8, TIME, null, ChangeKind.CHANGED),
                new ObjectRevision(7, TIME, ACTOR, ChangeKind.CREATED)), 21);

        HistoryView view = HistoryView.ofRevisions("syn-history", EN, "/entry/1/history", page, 2, 10,
                Instant::toString, id -> id == null ? null : "SYN Editor");

        assertThat(view.rows()).extracting(HistoryRow::type).containsExactly("Removed", "Changed", "Created");
        assertThat(view.rows()).extracting(HistoryRow::author).containsExactly("SYN Editor", null, "SYN Editor");
        assertThat(view.rows()).extracting(HistoryRow::changesUrl).startsWith("/entry/1/history/9/changes");
        assertThat(view.paging().pages()).isEqualTo(3);
        assertThat(view.paging().older()).isEqualTo("/entry/1/history?page=3");
        assertThat(render(HistoryView.VIEW, view)).doesNotContain("<form");
    }

    private static final ChangeLabels LABELS = new ChangeLabels() {
        @Override
        public String field(final String path) {
            return "L:" + path;
        }

        @Override
        public Optional<String> value(final String path, final Object value) {
            return "team.status".equals(path) ? Optional.of("status " + value) : Optional.empty();
        }
    };

    @Test
    void theValuesAreReadable() {
        Map<String, Object> member = new TreeMap<>(Map.of("status", "DONE", "operative", ACTOR));
        member.put("text", null);

        ChangesView view = ChangesView.of(HistoryTexts.forLocale(Locale.GERMAN), true, List.of(
                new FieldChange("name", "SYN <one>", null), new FieldChange("xp", 1234, 5),
                new FieldChange("open", true, false), new FieldChange("at", TIME, OffsetDateTime.parse(
                        "2026-12-28T12:00:00+01:00")), new FieldChange("tags", List.of("a", "b"), List.of()),
                new FieldChange("team", null, List.of(member))), LABELS, time -> "T" + time);

        assertThat(view.rows()).containsExactly(new ChangesView.Row("L:name", List.of("SYN <one>"), List.of()),
                new ChangesView.Row("L:xp", List.of("1.234"), List.of("5")),
                new ChangesView.Row("L:open", List.of("ja"), List.of("nein")),
                new ChangesView.Row("L:at", List.of("T" + TIME), List.of("T2026-12-28T11:00:00Z")),
                new ChangesView.Row("L:tags", List.of("a", "b"), List.of()),
                new ChangesView.Row("L:team", List.of(), List.of("L:team.operative: " + ACTOR
                        + "; L:team.status: status DONE")));
        assertThat(render(ChangesView.VIEW, view)).contains("<th scope=\"row\">L:name</th>", "SYN &lt;one&gt;", ">leer<",
                "<li class=\"torg-history-value\">b</li>").doesNotContain("nicht bekannt");
    }

    @Test
    void aWithheldFormerValueDoesNotLookEmpty() {
        List<FieldChange> changes = List.of(new FieldChange("name", ChangesView.NOT_SHOWN, "SYN"));

        assertThat(render(ChangesView.VIEW, ChangesView.of(EN, true, changes, path -> path, Instant::toString)))
                .contains(">not shown<").doesNotContain(">empty<");
        for (String text : List.of("de:nicht angezeigt", "fr:non affiché", "es:no se muestra")) {
            String[] parts = text.split(":");
            assertThat(ChangesView.of(HistoryTexts.forLocale(Locale.forLanguageTag(parts[0])), true, changes, path -> path,
                    Instant::toString).rows()).singleElement().satisfies(row ->
                    assertThat(row.before()).containsExactly(parts[1]));
        }
    }

    @Test
    void aRevisionThatTheReaderMayNotReadOffersNoChanges() {
        var page = new RevisionPage(List.of(new ObjectRevision(9L, TIME, null, ChangeKind.CHANGED),
                new ObjectRevision(4L, TIME, null, ChangeKind.CREATED)), 2);

        assertThat(HistoryView.ofRevisions("syn-history", EN, "/entry/1/history", page, 1, 10, Instant::toString,
                id -> null, revision -> revision == 9L).rows()).extracting(HistoryRow::changesUrl)
                .containsExactly("/entry/1/history/9/changes", null);
    }

    @Test
    void anUnknownStateBeforeIsSaidAndAnEmptyComparisonToo() {
        ChangeLabels plain = path -> path;
        assertThat(plain.value("name", "x")).isEmpty();
        assertThat(render(ChangesView.VIEW, ChangesView.of(EN, false, List.of(new FieldChange("name", null, "SYN")),
                plain, Instant::toString))).contains("The values before this change are not known.", ">unknown<");
        assertThat(render(ChangesView.VIEW, ChangesView.of(EN, true, List.of(), plain, Instant::toString)))
                .contains("This entry changed nothing that you may see.").doesNotContain("<table");
    }

    @Test
    void theStylesheetIsServedToEveryApplication() {
        assertThat(getClass().getResource("/META-INF/resources/torg/css/history.css")).isNotNull();
    }
}
