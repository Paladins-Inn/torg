/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Verifies the value types of the {@link EditorialCatalog} driving port. */
class EditorialCatalogTest {

    private static final int OFFSET = 5;
    private static final int LIMIT = 10;
    private static final long REVISION = 3L;

    private final UUID id = UUID.randomUUID();

    @Test
    void summaryWithoutMarkupKeyLeavesItUnset() {
        var summary = new EditorialCatalog.Summary("races", id, "Elf");

        assertThat(summary.markupKey()).isNull();
        assertThat(summary).isEqualTo(new EditorialCatalog.Summary("races", id, "Elf", null));
        assertThat(new EditorialCatalog.Summary("races", id, "Elf", "race:elf").markupKey()).isEqualTo("race:elf");
    }

    @Test
    void choiceQueriesCarryTheirPurpose() {
        var query = new EditorialCatalog.ChoiceQuery(EditorialCatalog.Purpose.CODEX_LINK, id, "perks", "fi", OFFSET, LIMIT);

        assertThat(query.purpose()).isEqualTo(EditorialCatalog.Purpose.CODEX_LINK);
        assertThat(query.offset()).isEqualTo(OFFSET);
        assertThat(query.limit()).isEqualTo(LIMIT);
        assertThat(EditorialCatalog.Purpose.values()).containsExactly(EditorialCatalog.Purpose.ASSIGNMENT,
                EditorialCatalog.Purpose.DRM_MARKER, EditorialCatalog.Purpose.CODEX_LINK,
                EditorialCatalog.Purpose.RELATIONSHIP);
    }

    @Test
    void pagesAreDecoupledFromTheSourceList() {
        var items = new ArrayList<EditorialCatalog.Summary>();
        items.add(new EditorialCatalog.Summary("races", id, "Elf"));
        var page = new EditorialCatalog.Page(items, null);
        items.clear();

        assertThat(page.items()).hasSize(1);
        assertThat(page.nextOffset()).isNull();
        assertThatThrownBy(() -> page.items().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void recordsExposeRevisionAndValues() {
        var record = new EditorialCatalog.Record(new EditorialCatalog.Summary("races", id, "Elf"), REVISION,
                Map.of("name", "Elf"));

        assertThat(record.revision()).isEqualTo(REVISION);
        assertThat(record.values()).containsEntry("name", "Elf");
    }

    @Test
    void relationDeltasDefaultToEmptyAndKeepSubmissionOrder() {
        var empty = new EditorialCatalog.RelationDelta(null, null);
        assertThat(empty.add()).isEmpty();
        assertThat(empty.remove()).isEmpty();

        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        var add = new LinkedHashSet<>(List.of(second, first));
        var delta = new EditorialCatalog.RelationDelta(add, Set.of(first));
        add.clear();

        assertThat(delta.add()).containsExactly(second, first);
        assertThat(delta.remove()).containsExactly(first);
        assertThatThrownBy(() -> delta.add().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> delta.remove().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void changesDefaultToEmptyAndKeepValueOrderIncludingClearedFields() {
        var empty = new EditorialCatalog.Change(null, null);
        assertThat(empty.values()).isEmpty();
        assertThat(empty.relationships()).isEmpty();

        var values = new LinkedHashMap<String, Object>();
        values.put("name", "Elf");
        values.put("description", null);
        var relationships = new HashMap<String, EditorialCatalog.RelationDelta>();
        relationships.put("perks", new EditorialCatalog.RelationDelta(Set.of(id), Set.of()));
        var change = new EditorialCatalog.Change(values, relationships);
        values.clear();
        relationships.clear();

        assertThat(change.values().keySet()).containsExactly("name", "description");
        assertThat(change.values()).containsEntry("name", "Elf").containsEntry("description", null);
        assertThat(change.relationships()).containsOnlyKeys("perks");
        assertThatThrownBy(() -> change.values().put("x", 1)).isInstanceOf(UnsupportedOperationException.class);
    }
}
