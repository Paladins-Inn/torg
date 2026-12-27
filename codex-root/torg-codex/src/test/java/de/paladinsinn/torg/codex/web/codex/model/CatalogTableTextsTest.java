/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex.model;

import de.paladinsinn.torg.codex.domain.catalog.ColumnDescriptor.CellKind;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The hidden texts of the catalog tables: the name of a clearance next to its Greek letter (A11Y-26), and the name of
 * the entry of a row for the links that name it (A11Y-28).
 */
class CatalogTableTextsTest {

    @Test
    void aClearanceCellNamesItsClearance() {
        assertThat(cell(CellKind.CLEARANCE_BADGE, "α").clearanceName()).isEqualTo("Alpha");
        assertThat(cell(CellKind.CLEARANCE_BADGE, "Ω").clearanceName()).isEqualTo("Omega");
    }

    @Test
    void anEmptyClearanceCellAndOtherCellsHaveNoClearanceName() {
        assertThat(cell(CellKind.CLEARANCE_BADGE, "").clearanceName()).isEmpty();
        assertThat(cell(CellKind.CLEARANCE_BADGE, null).clearanceName()).isEmpty();
        assertThat(cell(CellKind.TEXT, "α").clearanceName()).isEmpty();
    }

    @Test
    void theRowIsNamedByItsPrimaryLink() {
        TableRowViewModel row = new TableRowViewModel("/publications/syn",
                List.of(cell(CellKind.TEXT, "Other"), cell(CellKind.PRIMARY_LINK, "SYN Core Rules"),
                        cell(CellKind.PRIMARY_LINK, "Second")));

        assertThat(row.primaryText()).isEqualTo("SYN Core Rules");
    }

    @Test
    void aRowWithoutPrimaryLinkHasNoName() {
        assertThat(new TableRowViewModel("/x", List.of(cell(CellKind.TEXT, "Other"))).primaryText()).isEmpty();
    }

    private static TableCellViewModel cell(final CellKind kind, final String text) {
        return new TableCellViewModel(kind, text, "", List.of(), null);
    }
}
