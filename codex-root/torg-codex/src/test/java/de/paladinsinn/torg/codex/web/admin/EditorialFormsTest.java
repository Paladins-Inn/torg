/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Field;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Kind;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.RelationDelta;
import org.junit.jupiter.api.Test;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Select controls and relationship selections of the editorial form (ADR-034): reference fields become selects
 * that keep the posted values, and a relationship's complete selection becomes the explicit UUID delta, never
 * removing read-only members.
 */
class EditorialFormsTest {
    private static final UUID A = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID B = UUID.fromString("00000000-0000-0000-0000-00000000000b");
    private static final UUID C = UUID.fromString("00000000-0000-0000-0000-00000000000c");
    private static final Field LISTS = new Field("lists", "Lists", Kind.REFERENCE, false, true, true, List.of(),
            List.of(), "spell-lists", true);
    private static final Field GROUP = new Field("group", "Group", Kind.REFERENCE, false, true, false, List.of(),
            List.of(), "groups", true);
    private static final Field COSMS = new Field("cosms", "Cosms", Kind.REFERENCE, false, true, true, List.of(),
            List.of(), "cosms", false);
    private static final Field TAGS = new Field("tags", "Tags", Kind.REFERENCE, false, true, true, List.of(),
            List.of(), "tags", false);
    private static final Field PARENT = new Field("parent", "Parent tag", Kind.REFERENCE, false, true, false,
            List.of(), List.of(), "tags", false);
    private static final Field WEAPONRY = new Field("weaponry", "Weaponry", Kind.RECORD, false, true, true, List.of(),
            List.of(new Field("weapon", "Weapon", Kind.REFERENCE, true, true, false, List.of(), List.of(), "items",
                            false),
                    new Field("amount", "Amount", Kind.INTEGER, false, true, false, List.of(), List.of(), null, false)),
            "items", false);
    private static final Map<String, Object> SAVED = Map.of(
            "lists", List.of(member(A, "List A", true), member(B, "List B", false)),
            "group", List.of(member(A, "Group A", true)));
    private static final EditorialForms.Labels LABELS = (area, value) -> C.toString().equals(value)
            ? Optional.of(area + " C") : Optional.empty();
    private static final EditorialViews.Search SEARCH = new EditorialViews.Search(List.of(), null, "/remote",
            "/fallback");

    private static Map<String, Object> member(UUID id, String name, boolean editable) {
        return Map.of("id", id.toString(), "name", name, "editable", editable);
    }

    private static MultiValueMap<String, String> form(String... pairs) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            form.add(pairs[i], pairs[i + 1]);
        }
        return form;
    }

    @Test
    void aSelectionAddsNewRecordsAndRemovesOnlyEditableMembers() {
        var change = EditorialForms.change(form("relationships.lists.present", "", "relationships.lists.selected",
                C.toString()), List.of(LISTS), SAVED);

        assertThat(change.relationships()).containsOnlyKeys("lists");
        RelationDelta delta = change.relationships().get("lists");
        assertThat(delta.add()).containsExactly(C);
        assertThat(delta.remove()).as("the read-only member B stays").containsExactly(A);
    }

    @Test
    void anUnchangedSelectionIsNoChange() {
        var change = EditorialForms.change(form("relationships.lists.present", "", "relationships.lists.selected",
                A.toString(), "relationships.lists.selected", B.toString()), List.of(LISTS), SAVED);

        assertThat(change.relationships()).isEmpty();
    }

    @Test
    void aSingleRelationshipOnlyAddsTheNewChoiceAndAnEmptyChoiceKeepsTheCurrentOne() {
        var moved = EditorialForms.change(form("relationships.group.present", "", "relationships.group.selected",
                C.toString()), List.of(GROUP), SAVED);
        var kept = EditorialForms.change(form("relationships.group.present", "", "relationships.group.selected", ""),
                List.of(GROUP), SAVED);

        assertThat(moved.relationships().get("group").add()).containsExactly(C);
        assertThat(moved.relationships().get("group").remove()).isEmpty();
        assertThat(kept.relationships()).isEmpty();
    }

    @Test
    void explicitDeltasAreStillAcceptedAndTheCreationOverloadHasNoMembers() {
        var explicit = EditorialForms.change(form("relationships.lists.add", C.toString(),
                "relationships.lists.remove", A.toString()), List.of(LISTS), SAVED);
        var creation = EditorialForms.change(form("relationships.lists.present", "", "relationships.lists.selected",
                A.toString()), List.of(LISTS));

        assertThat(explicit.relationships().get("lists").add()).containsExactly(C);
        assertThat(explicit.relationships().get("lists").remove()).containsExactly(A);
        assertThat(creation.relationships().get("lists").add()).containsExactly(A);
        assertThat(creation.relationships().get("lists").remove()).isEmpty();
    }

    @Test
    void referenceFieldsBecomeSelectsWithPreloadedOrSearchedOptions() {
        var sources = Map.of(
                "cosms", new EditorialViews.Source(List.of(new EditorialViews.Option("aysle", "Aysle", false),
                        new EditorialViews.Option("nile", "Nile Empire", false)), null),
                "tags", new EditorialViews.Source(List.of(), "/tags"),
                "parent", new EditorialViews.Source(List.of(), "/parent"),
                "weaponry", new EditorialViews.Source(List.of(), "/items"));
        Map<String, Object> saved = Map.of("cosms", List.of("nile", "lost"),
                "tags", List.of(Map.of("id", A.toString(), "name", "Magic › Fire"), C.toString()),
                "parent", C.toString(),
                "weaponry", List.of(Map.of("weapon", C.toString(), "amount", 2)));

        var inputs = EditorialForms.inputs(List.of(COSMS, TAGS, PARENT, WEAPONRY), saved, null, sources, Map.of(),
                LABELS, EditorialViews.Authoring.NONE);

        var cosms = inputs.get(0);
        assertThat(cosms.kind()).isEqualTo("select");
        assertThat(cosms.multiple()).isTrue();
        assertThat(cosms.remote()).isNull();
        assertThat(cosms.creatable()).isFalse();
        assertThat(cosms.options()).containsExactly(new EditorialViews.Option("aysle", "Aysle", false),
                new EditorialViews.Option("nile", "Nile Empire", true), new EditorialViews.Option("lost", "lost", true));
        var tags = inputs.get(1);
        assertThat(tags.creatable()).isTrue();
        assertThat(tags.remote()).isEqualTo("/tags");
        assertThat(tags.options()).containsExactly(new EditorialViews.Option(A.toString(), "Magic › Fire", true),
                new EditorialViews.Option(C.toString(), "tags C", true));
        var parent = inputs.get(2);
        assertThat(parent.multiple()).isFalse();
        assertThat(parent.options()).containsExactly(new EditorialViews.Option(C.toString(), "tags C", true));
        var weaponry = inputs.get(3);
        assertThat(weaponry.kind()).isEqualTo("rows");
        assertThat(weaponry.columns().get(0).reference()).isTrue();
        assertThat(weaponry.columns().get(0).remote()).isEqualTo("/items");
        assertThat(weaponry.columns().get(0).label(C.toString())).isEqualTo("items C");
        assertThat(weaponry.columns().get(0).label("unknown")).isEqualTo("unknown");
        assertThat(weaponry.columns().get(1).reference()).isFalse();
    }

    @Test
    void draftValuesAndMissingSourcesAreKept() {
        var single = new Field("parent", "Parent tag", Kind.REFERENCE, false, true, false, List.of(), List.of(),
                "tags", false);
        var inputs = EditorialForms.inputs(List.of(COSMS, single, WEAPONRY), Map.of("parent",
                        Map.of("id", A.toString(), "name", "Saved parent")),
                form("values.cosms", "", "values.cosms", "aysle", "values.weaponry.weapon", "",
                        "values.weaponry.amount", "3"), Map.of(), Map.of(), LABELS, EditorialViews.Authoring.NONE);

        assertThat(inputs.get(0).options()).containsExactly(new EditorialViews.Option("aysle", "aysle", true));
        assertThat(inputs.get(0).remote()).isNull();
        assertThat(inputs.get(1).options()).containsExactly(new EditorialViews.Option(A.toString(), "Saved parent",
                true));
        assertThat(inputs.get(2).columns().get(0).remote()).isNull();
        assertThat(inputs.get(2).columns().get(0).reference()).isFalse();
    }

    @Test
    void aBlankSingleReferenceHasNoSelectedOption() {
        var inputs = EditorialForms.inputs(List.of(PARENT), Map.of(), null, Map.of(), Map.of(), LABELS,
                EditorialViews.Authoring.NONE);

        assertThat(inputs.getFirst().kind()).isEqualTo("select");
        assertThat(inputs.getFirst().options()).isEmpty();
    }

    @Test
    void relationshipsShowMembersLockedOrEditableTheDraftSelectionAndSearchResults() {
        var search = new EditorialViews.Search(List.of(new EditorialViews.Option(A.toString(), "List A", false),
                new EditorialViews.Option(UUID.randomUUID().toString(), "Found", false)), 25, "/remote", "/fallback");
        var input = EditorialForms.inputs(List.of(LISTS), SAVED, form("relationships.lists.present", "",
                        "relationships.lists.selected", B.toString(), "relationships.lists.selected", C.toString(),
                        "relationships.lists.selected", UUID.randomUUID().toString(), "relationships.lists.q", "Fo"),
                Map.of(), Map.of("lists", search), LABELS, EditorialViews.Authoring.NONE).getFirst();

        assertThat(input.kind()).isEqualTo("relationship");
        assertThat(input.name()).isEqualTo("relationships.lists");
        assertThat(input.id()).isEqualTo("relation-lists");
        assertThat(input.multiple()).isTrue();
        assertThat(input.remote()).isEqualTo("/remote");
        assertThat(input.locked()).containsExactly(B.toString());
        assertThat(input.options()).extracting(EditorialViews.Option::label, EditorialViews.Option::checked)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("List A", false),
                        org.assertj.core.groups.Tuple.tuple("List B", true),
                        org.assertj.core.groups.Tuple.tuple("spell-lists C", true),
                        org.assertj.core.groups.Tuple.tuple("Found", false));
        assertThat(input.relation()).isEqualTo(new EditorialViews.Relation(false, "Fo", 25, "/fallback"));
    }

    @Test
    void relationshipsKeepTheStoredMembersOrApplyExplicitDeltasOfADraft() {
        var stored = EditorialForms.inputs(List.of(GROUP), SAVED, null, Map.of(), Map.of("group", SEARCH), LABELS,
                EditorialViews.Authoring.NONE).getFirst();
        var explicit = EditorialForms.inputs(List.of(LISTS), SAVED, form("relationships.lists.remove", A.toString(),
                        "relationships.lists.add", C.toString()), Map.of(), Map.of("lists", SEARCH), LABELS,
                EditorialViews.Authoring.NONE).getFirst();

        assertThat(stored.multiple()).isFalse();
        assertThat(stored.relation().single()).isTrue();
        assertThat(stored.relation().query()).isEmpty();
        assertThat(stored.options()).containsExactly(new EditorialViews.Option(A.toString(), "Group A", true));
        assertThat(explicit.options()).containsExactly(new EditorialViews.Option(A.toString(), "List A", false),
                new EditorialViews.Option(B.toString(), "List B", true),
                new EditorialViews.Option(C.toString(), "spell-lists C", true));
    }

    @Test
    void membersIgnoreValuesThatAreNoMemberLists() {
        assertThat(EditorialForms.members("plain")).isEmpty();
        assertThat(EditorialForms.members(List.of("plain"))).isEmpty();
        assertThat(EditorialForms.members(List.of(member(A, "A", true))))
                .containsExactly(new EditorialForms.Member(A.toString(), "A", true));
    }

    @Test
    void aPagePreviewSelectsThePreviewTabAndOpensTheWindowOnItsOwnPath() {
        var chrome = new EditorialViews.Chrome("t", null, null, null);
        var preview = EditorialViews.Preview.unavailable(List.of(), List.of());
        var editing = new EditorialViews.EditPage(chrome, "spells", "Spells", A, "n", "0", List.of(), List.of(), false,
                null);
        var previewing = new EditorialViews.EditPage(chrome, "spells", "Spells", null, "n", null, List.of(), List.of(),
                false, preview);

        assertThat(editing.previewActive()).isFalse();
        assertThat(previewing.previewActive()).isTrue();
        assertThat(editing.previewWindowPath()).isEqualTo("/admin/catalog/spells/" + A + "/preview/window");
        assertThat(previewing.previewWindowPath()).isEqualTo("/admin/catalog/spells/preview/window");
        assertThat(new EditorialViews.Options(List.of(), null).options()).isEmpty();
        assertThat(new EditorialViews.Source(null, "/r").options()).isEmpty();
        assertThat(new EditorialViews.Relation(true, null, null, "/f").query()).isEmpty();
        assertThat(new EditorialViews.Column("k", "l", false, "/r", null).options()).isEmpty();
        assertThat(EditorialViews.Input.builder().build().locked()).isEmpty();
    }
}
