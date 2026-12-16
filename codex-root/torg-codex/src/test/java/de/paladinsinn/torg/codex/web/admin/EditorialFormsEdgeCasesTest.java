/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Field;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Kind;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import org.junit.jupiter.api.Test;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Edge cases of the native editorial form: blank and missing submissions, malformed relationship UUIDs, uneven
 * row columns, read-only relationships and the mapping of diagnostics to the controls they are tied to (FR-021).
 */
class EditorialFormsEdgeCasesTest {
    private static final String C = "00000000-0000-0000-0000-00000000000c";
    private static final Field TITLE = new Field("title", "Title", Kind.TEXT, true, true, false, List.of(), List.of(),
            null, false);
    private static final Field ALIASES = new Field("aliases", "Aliases", Kind.TEXT, false, true, true, List.of(),
            List.of(), null, false);
    private static final Field SKILLS = new Field("skills", "Skills", Kind.RECORD, false, true, true, List.of(),
            List.of(new Field("name", "Name", Kind.TEXT, false, true, false, List.of(), List.of(), null, false),
                    new Field("value", "Value", Kind.INTEGER, false, true, false, List.of(), List.of(), null, false)),
            null, false);
    private static final Field WEAPONRY = new Field("weaponry", "Weaponry", Kind.RECORD, false, true, true, List.of(),
            List.of(new Field("weapon", "Weapon", Kind.REFERENCE, true, true, false, List.of(), List.of(), "items",
                            false),
                    new Field("amount", "Amount", Kind.INTEGER, false, true, false, List.of(), List.of(), null, false)),
            "items", false);
    private static final Field STATS = new Field("stats", "Stats", Kind.RECORD, false, true, false, List.of(),
            List.of(new Field("strength", "Strength", Kind.INTEGER, false, true, false, List.of(), List.of(), null,
                    false)), null, false);
    private static final Field LISTS = new Field("lists", "Lists", Kind.REFERENCE, false, true, true, List.of(),
            List.of(), "spell-lists", true);
    private static final Field FIXED_LISTS = new Field("lists", "Lists", Kind.REFERENCE, false, false, true, List.of(),
            List.of(), "spell-lists", true);
    private static final Field CREATED = new Field("created", "Created", Kind.TEXT, false, false, false, List.of(),
            List.of(), null, false);
    private static final EditorialForms.Labels LABELS = (area, value) -> C.equals(value)
            ? Optional.of(area + " C") : Optional.empty();

    @Test
    void filledDropsMissingNullAndBlankSubmissions() {
        assertThat(EditorialForms.filled(null)).isEmpty();
        assertThat(EditorialForms.filled(Arrays.asList(null, " ", " kept "))).containsExactly("kept");
    }

    @Test
    void aMalformedRelationshipIdIsRejectedAsInvalidForItsField() {
        var form = form("relationships.lists.add", "not-a-uuid");

        assertThatThrownBy(() -> EditorialForms.change(form, List.of(LISTS)))
                .isInstanceOfSatisfying(EditorialCatalogException.class, failure -> {
                    assertThat(failure.reason()).isEqualTo(EditorialCatalogException.Reason.INVALID);
                    assertThat(failure.issues()).containsExactly(new EditorialCatalog.Issue("lists", "type",
                            "Expected record UUIDs."));
                });
    }

    @Test
    void rowsKeepUnevenColumnsAndMalformedNumbersAndSkipBlankRows() {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("values.skills", "");
        form.addAll("values.skills.name", Arrays.asList("Fire", "Ice", null));
        form.addAll("values.skills.value", List.of("3", "many", " 5 ", ""));
        form.add("values.title", null);

        var change = EditorialForms.change(form, List.of(SKILLS, TITLE));

        assertThat(change.values()).containsEntry("title", null);
        @SuppressWarnings("unchecked")
        var rows = (List<Map<String, Object>>) change.values().get("skills");
        assertThat(rows).hasSize(3);
        assertThat(rows.get(0)).containsEntry("name", "Fire").containsEntry("value", 3);
        assertThat(rows.get(1)).as("a malformed number is passed on for the shared rules to reject")
                .containsEntry("name", "Ice").containsEntry("value", "many");
        assertThat(rows.get(2)).containsEntry("name", null).containsEntry("value", 5);
    }

    @Test
    void readOnlyRelationshipsAndValuesAreDisplayedNotEditable() {
        var inputs = EditorialForms.inputs(List.of(FIXED_LISTS, CREATED), Map.of("lists", List.of("List A", "List B")),
                null, Map.of(), Map.of(), LABELS, EditorialViews.Authoring.NONE);
        var created = EditorialForms.inputs(List.of(CREATED), Map.of("created", 2026), null, Map.of(), Map.of(),
                LABELS, EditorialViews.Authoring.NONE);

        assertThat(inputs).extracting(EditorialViews.Input::kind).containsExactly("readonly", "readonly");
        assertThat(inputs.get(0).value()).isEqualTo("List A, List B");
        assertThat(inputs.get(1).value()).as("a missing value is shown empty").isEmpty();
        assertThat(created.getFirst().value()).isEqualTo("2026");
    }

    @Test
    void draftRowsKeepFilledRowsAndDropBlankOnes() {
        MultiValueMap<String, String> draft = new LinkedMultiValueMap<>();
        draft.add("values.skills", "");
        draft.addAll("values.skills.name", Arrays.asList("Fire", null, ""));
        draft.addAll("values.skills.value", List.of("3", ""));
        draft.add("values.weaponry", "");
        draft.addAll("values.weaponry.weapon", List.of("", C));
        draft.addAll("values.weaponry.amount", List.of("2", "1"));

        var inputs = EditorialForms.inputs(List.of(SKILLS, WEAPONRY), Map.of(), draft, Map.of("weaponry",
                new EditorialViews.Source(List.of(), "/items")), Map.of(), LABELS, EditorialViews.Authoring.NONE);

        assertThat(inputs.get(0).rows()).containsExactly(new EditorialViews.Row(List.of("Fire", "3")));
        assertThat(inputs.get(1).rows()).containsExactly(new EditorialViews.Row(List.of("", "2")),
                new EditorialViews.Row(List.of(C, "1")));
        assertThat(inputs.get(1).columns().getFirst().options()).as("a blank reference cell names no record")
                .containsExactly(new EditorialViews.Option(C, "items C", true));
    }

    @Test
    void savedRowsSkipEntriesThatAreNoRowsAndShowMissingCellsEmpty() {
        var inputs = EditorialForms.inputs(List.of(SKILLS), Map.of("skills", List.of("junk", Map.of("name", "Fire"))),
                null, Map.of(), Map.of(), LABELS, EditorialViews.Authoring.NONE);

        assertThat(inputs.getFirst().rows()).containsExactly(new EditorialViews.Row(List.of("Fire", "")));
    }

    @Test
    void emptyOrNullDraftValuesShowAnEmptyControl() {
        MultiValueMap<String, String> draft = new LinkedMultiValueMap<>();
        draft.put("values.title", new ArrayList<>());
        draft.add("values.stats.strength", null);
        draft.addAll("values.aliases", Arrays.asList(null, "Flame", " "));

        var inputs = EditorialForms.inputs(List.of(TITLE, STATS, ALIASES), Map.of("title", "Saved",
                        "stats", Map.of("strength", 8), "aliases", List.of("Saved alias")), draft, Map.of(), Map.of(),
                LABELS, EditorialViews.Authoring.NONE);

        assertThat(inputs.get(0).value()).as("an empty submission replaces the saved title").isEmpty();
        assertThat(inputs.get(1).value()).as("a null submission replaces the saved strength").isEmpty();
        assertThat(inputs.get(2).values()).containsExactly("Flame");
    }

    @Test
    void controlsListOnlyEditableFieldsNamedAsTheyAreRendered() {
        assertThat(EditorialForms.controls(List.of(CREATED, LISTS, STATS, SKILLS))).containsExactly(
                new EditorialForms.Control("relationships.lists", "relation-lists"),
                new EditorialForms.Control("values.stats.strength", "field-stats-strength"),
                new EditorialForms.Control("values.skills", "field-skills"));
    }

    @Test
    void diagnosticsAreTiedToTheirControlOrLeftToTheSummary() {
        var controls = EditorialForms.controls(List.of(LISTS, STATS, SKILLS));
        var issues = Arrays.asList(
                new EditorialCatalog.Issue(null, "stale", "No field"),
                new EditorialCatalog.Issue(" ", "stale", "Blank field"),
                new EditorialCatalog.Issue("stats", "required", "Strength is required"),
                new EditorialCatalog.Issue("skills.0.value", "type", "Expected a number"),
                new EditorialCatalog.Issue("lists", "denied", "Not allowed"),
                new EditorialCatalog.Issue(".hidden", "type", "Leading dot"),
                new EditorialCatalog.Issue("unknown", "type", "Unknown field"));

        Map<String, List<String>> expected = new LinkedHashMap<>();
        expected.put("field-stats-strength", List.of("Strength is required"));
        expected.put("field-skills", List.of("Expected a number"));
        expected.put("relation-lists", List.of("Not allowed"));
        assertThat(EditorialForms.problems(controls, issues)).containsExactlyEntriesOf(expected);
    }

    private static MultiValueMap<String, String> form(String... pairs) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            form.add(pairs[i], pairs[i + 1]);
        }
        return form;
    }
}
