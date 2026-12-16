/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Change;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.ChoiceQuery;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Field;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Issue;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Kind;
import de.paladinsinn.torg.codex.application.port.out.EntryTagPort;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.model.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tags of catalog entries in the editorial use cases (ADR-035): the field of taggable categories, validation of
 * chosen and new tags, the labelled stored assignment and the tag choices.
 */
class EditorialTagsTest {
    private static final UUID ENTRY = UUID.randomUUID();
    private final Tag magic = new Tag(UUID.randomUUID(), "Magic", null, null, null);
    private final Tag fire = new Tag(UUID.randomUUID(), "Fire", null, magic.id(), null);
    private final Tag gear = new Tag(UUID.randomUUID(), "Gear", null, null, null);
    private final Map<UUID, Set<UUID>> stored = new LinkedHashMap<>();
    private final EntryTagPort port = (area, entries) -> area == CatalogArea.SPELL ? Map.copyOf(stored) : Map.of();
    private final EditorialTags tags = new EditorialTags(() -> List.of(magic, fire, gear), port);

    private static Change change(final Object tags) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("name", "Name");
        values.put(EditorialTags.FIELD, tags);
        return new Change(values, null);
    }

    @Test
    void taggableCategoriesGainTheTagFieldUnlessTaggingIsDisabled() {
        Field name = new Field("name", "Name", Kind.TEXT, true, true, false, List.of(), List.of(), null, false);

        List<Field> spell = tags.fields(CatalogArea.SPELL, List.of(name));
        assertThat(spell).hasSize(2);
        assertThat(spell.get(1)).isEqualTo(new Field("tags", "Tags", Kind.REFERENCE, false, true, true, List.of(),
                List.of(), "tags", false));
        assertThat(tags.fields(CatalogArea.TAG, List.of(name))).containsExactly(name);
        assertThat(tags.fields(CatalogArea.PUBLICATION, List.of(name))).containsExactly(name);
        assertThat(EditorialTags.NONE.fields(CatalogArea.SPELL, List.of(name))).containsExactly(name);
        assertThat(EditorialTags.NONE.taggable(CatalogArea.SPELL)).isFalse();
    }

    @Test
    void theRecordFieldsNeverSeeTheTagValue() {
        Change submitted = change(List.of(gear.id().toString()));

        assertThat(tags.withoutTags(CatalogArea.SPELL, submitted).values()).containsOnlyKeys("name");
        assertThat(tags.withoutTags(CatalogArea.TAG, submitted)).isSameAs(submitted);
        Change untagged = new Change(Map.of("name", "Name"), null);
        assertThat(tags.withoutTags(CatalogArea.SPELL, untagged)).isSameAs(untagged);
    }

    @Test
    void storedTagsAreLabelledWithTheirPathsAndSortedWhileVanishedTagsAreOmitted() {
        stored.put(ENTRY, Set.of(gear.id(), fire.id(), UUID.randomUUID()));

        assertThat(tags.values(CatalogArea.SPELL, ENTRY)).containsExactly(
                Map.of("id", gear.id().toString(), "name", "Gear"),
                Map.of("id", fire.id().toString(), "name", "Magic › Fire"));
        assertThat(tags.values(CatalogArea.ITEM, ENTRY)).isEmpty();
    }

    @Test
    void chosenTagsAndNewNamesBecomeTheAssignment() {
        List<Issue> issues = new ArrayList<>();
        var tagging = tags.prepare(CatalogArea.SPELL, change(Arrays.asList(gear.id().toString(), " ", null,
                "new:  magic ", "new:Ice", "new:ice", "new:Frost")), issues);

        assertThat(issues).isEmpty();
        assertThat(tagging.assigned()).containsExactly(gear.id(), magic.id());
        assertThat(tagging.created()).containsExactly("Ice", "Frost");
    }

    @Test
    void untouchedOrClearedTagsAreDistinguished() {
        List<Issue> issues = new ArrayList<>();

        assertThat(tags.prepare(CatalogArea.SPELL, new Change(Map.of("name", "Name"), null), issues)).isNull();
        assertThat(tags.prepare(CatalogArea.TAG, change(List.of()), issues)).isNull();
        var cleared = tags.prepare(CatalogArea.SPELL, change(null), issues);
        assertThat(cleared.assigned()).isEmpty();
        assertThat(cleared.created()).isEmpty();
        assertThat(issues).isEmpty();
    }

    @Test
    void malformedUnknownAndOversizedTagsAreReported() {
        List<Issue> issues = new ArrayList<>();

        assertThat(tags.prepare(CatalogArea.SPELL, change("not a list"), issues)).isNull();
        tags.prepare(CatalogArea.SPELL, change(List.of("no-uuid", UUID.randomUUID().toString(), "new:  ",
                "new:" + "x".repeat(EditorialTags.MAX_NAME_LENGTH + 1))), issues);

        assertThat(issues).extracting(Issue::field).containsOnly("tags");
        assertThat(issues).extracting(Issue::code)
                .containsExactly("type", "type", "unknown-reference", "invalid", "invalid");
    }

    @Test
    void choicesWithTheSamePathAreOrderedByIdentity() {
        Tag first = new Tag(new UUID(0, 1), "Twin", null, null, null);
        Tag second = new Tag(new UUID(0, 2), "Twin", null, null, null);
        var twins = new EditorialTags(() -> List.of(second, first), port)
                .choices(new ChoiceQuery(EditorialCatalog.Purpose.RELATIONSHIP, null, "tags", "twin", 0, 10));

        assertThat(twins.items()).extracting(EditorialCatalog.Summary::id).containsExactly(first.id(), second.id());
    }

    @Test
    void choicesFilterByNameAndPageByPath() {
        var first = tags.choices(new ChoiceQuery(EditorialCatalog.Purpose.RELATIONSHIP, null, "tags", null, 0, 2));
        var rest = tags.choices(new ChoiceQuery(EditorialCatalog.Purpose.RELATIONSHIP, null, "tags", "", 2, 2));
        var fireOnly = tags.choices(new ChoiceQuery(EditorialCatalog.Purpose.RELATIONSHIP, null, "tags", " FIR ", 0,
                10));

        assertThat(first.items()).extracting(EditorialCatalog.Summary::name).containsExactly("Gear", "Magic");
        assertThat(first.nextOffset()).isEqualTo(2);
        assertThat(rest.items()).extracting(EditorialCatalog.Summary::name).containsExactly("Magic › Fire");
        assertThat(rest.nextOffset()).isNull();
        assertThat(fireOnly.items()).containsExactly(new EditorialCatalog.Summary("tags", fire.id(), "Magic › Fire",
                fire.id().toString()));
    }
}
