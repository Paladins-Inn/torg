/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.catalog;

import de.paladinsinn.torg.codex.domain.catalog.ColumnDescriptor.CellKind;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;
import de.paladinsinn.torg.codex.domain.model.ClearanceLevel;
import de.paladinsinn.torg.codex.domain.model.Perk;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the column factories of {@link ColumnDescriptor} and the values their extractors produce.
 */
class ColumnDescriptorTest {

    private static final UUID ID = UUID.fromString("11111111-2222-3333-4444-555555555555");
    private static final Note WITH_CLEARANCE = new Note(ID, "Errata", ClearanceLevel.GAMMA, "body");
    private static final Note WITHOUT_CLEARANCE = new Note(ID, "Notes", null, null);

    /** Minimal catalog entry with an optional clearance and an optional text, the shape every column factory reads. */
    private record Note(UUID id, String name, ClearanceLevel clearanceLevel, String text) implements CatalogEntry {
        @Override
        public CatalogArea catalogArea() {
            return CatalogArea.TAG;
        }

        @Override
        public Optional<ClearanceLevel> clearance() {
            return Optional.ofNullable(clearanceLevel);
        }
    }

    @Test
    void primaryNameLinksTheEntryName() {
        ColumnDescriptor<CatalogEntry> column = ColumnDescriptor.primaryName();

        assertThat(column.key()).isEqualTo("name");
        assertThat(column.header()).isEqualTo("Name");
        assertThat(column.kind()).isEqualTo(CellKind.PRIMARY_LINK);
        assertThat(column.sortable()).isTrue();
        assertThat(column.textExtractor().apply(WITH_CLEARANCE)).isEqualTo("Errata");
        assertThat(column.listExtractor().apply(WITH_CLEARANCE)).isEmpty();
    }

    @Test
    void clearanceShowsSymbolAndFullNameBadge() {
        ColumnDescriptor<CatalogEntry> column = ColumnDescriptor.clearance();

        assertThat(column.kind()).isEqualTo(CellKind.CLEARANCE_BADGE);
        assertThat(column.textExtractor().apply(WITH_CLEARANCE)).isEqualTo("γ");
        assertThat(column.listExtractor().apply(WITH_CLEARANCE)).containsExactly("gamma");
        assertThat(column.textExtractor().apply(WITHOUT_CLEARANCE)).isEmpty();
        assertThat(column.listExtractor().apply(WITHOUT_CLEARANCE)).isEmpty();
    }

    @Test
    void cosmsListsSortedNormalizedSlugs() {
        ColumnDescriptor<CatalogEntry> column = ColumnDescriptor.cosms();
        Perk perk = new Perk(ID, "Perk", null, Set.of("core"), false, Set.of("Tharkold", "Aysle"), null, null, null, null);

        assertThat(column.kind()).isEqualTo(CellKind.COSM_BADGES);
        assertThat(column.textExtractor().apply(perk)).isEqualTo("aysle, tharkold");
        assertThat(column.listExtractor().apply(perk)).containsExactly("aysle", "tharkold");
        assertThat(column.textExtractor().apply(WITH_CLEARANCE)).isEmpty();
        assertThat(column.listExtractor().apply(WITH_CLEARANCE)).isEmpty();
    }

    @Test
    void scalarFactoriesReplaceNullWithEmptyText() {
        List<ColumnDescriptor<Note>> columns = List.of(
                ColumnDescriptor.text("text", "Text", true, Note::text),
                ColumnDescriptor.markup("markup", "Markup", Note::text),
                ColumnDescriptor.groupBadge("group", "Group", false, Note::text),
                ColumnDescriptor.externalLink("link", "Link", Note::text),
                ColumnDescriptor.download("download", "Download", Note::text));

        assertThat(columns).extracting(ColumnDescriptor::kind).containsExactly(
                CellKind.TEXT, CellKind.MARKUP, CellKind.GROUP_BADGE, CellKind.EXTERNAL_LINK, CellKind.DOWNLOAD_LINK);
        assertThat(columns).extracting(ColumnDescriptor::sortable).containsExactly(true, false, false, false, false);
        for (ColumnDescriptor<Note> column : columns) {
            assertThat(column.textExtractor().apply(WITH_CLEARANCE)).as(column.key()).isEqualTo("body");
            assertThat(column.textExtractor().apply(WITHOUT_CLEARANCE)).as(column.key()).isEmpty();
            assertThat(column.listExtractor().apply(WITH_CLEARANCE)).as(column.key()).isEmpty();
        }
    }

    @Test
    void flagRendersYesOrEmpty() {
        ColumnDescriptor<Note> column = ColumnDescriptor.flag("hasText", "Has Text", a -> a.text() != null);

        assertThat(column.kind()).isEqualTo(CellKind.BOOLEAN_FLAG);
        assertThat(column.sortable()).isTrue();
        assertThat(column.textExtractor().apply(WITH_CLEARANCE)).isEqualTo("Yes");
        assertThat(column.textExtractor().apply(WITHOUT_CLEARANCE)).isEmpty();
        assertThat(column.listExtractor().apply(WITH_CLEARANCE)).isEmpty();
    }
}
