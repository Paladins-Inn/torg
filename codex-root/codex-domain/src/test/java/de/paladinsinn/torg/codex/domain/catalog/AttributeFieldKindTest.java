/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.catalog;

import de.paladinsinn.torg.codex.domain.catalog.DetailSectionDescriptor.AttributeField;
import de.paladinsinn.torg.codex.domain.model.Publication;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AttributeFieldKindTest {
    private static final Publication PUBLICATION =
            new Publication(UUID.randomUUID(), "deck-core", "Drama Deck", 287803, null, Set.of(287803));

    @Test
    void linkFieldsRenderTheirValueAsLinkAndNotAsMarkup() {
        AttributeField<Publication> field = AttributeField.link("Store", Publication::productUrl);

        assertThat(field.renderAsLink()).isTrue();
        assertThat(field.renderAsMarkup()).isFalse();
        assertThat(field.valueExtractor().apply(PUBLICATION)).isEqualTo("https://www.drivethrurpg.com/product/287803");
    }

    @Test
    void plainAndMarkupFieldsAreNoLinks() {
        assertThat(AttributeField.<Publication>plain("Name", Publication::name).renderAsLink()).isFalse();
        assertThat(AttributeField.<Publication>markup("Name", Publication::name).renderAsLink()).isFalse();
    }

    @Test
    @SuppressWarnings("unchecked")
    void thePublicationStoreAttributeIsALink() {
        CatalogCategoryDescriptor<Publication> descriptor =
                CatalogCategoryRegistry.forArea(CatalogArea.PUBLICATION, Publication.class);

        assertThat(descriptor.detailSections())
                .filteredOn(DetailSectionDescriptor.Attributes.class::isInstance)
                .map(section -> (DetailSectionDescriptor.Attributes<Publication>) section)
                .flatMap(DetailSectionDescriptor.Attributes::fields)
                .filteredOn(field -> field.label().equals("DriveThruRPG Store"))
                .singleElement()
                .satisfies(field -> assertThat(field.renderAsLink()).isTrue());
    }
}
