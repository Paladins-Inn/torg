/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.model;

import de.paladinsinn.torg.codex.domain.access.EditorialScope;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.catalog.CatalogCategoryRegistry;
import de.paladinsinn.torg.codex.domain.catalog.DetailSectionDescriptor.GalleryImage;
import de.paladinsinn.torg.codex.domain.catalog.DetailSectionDescriptor.ImageGallery;
import de.paladinsinn.torg.codex.domain.markup.EntityType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** The faction as a product-bound entry (ADR-019, ADR-043), its editorial scope (ADR-025), slug rule, and images. */
class FactionTest {
    private static final UUID ID = UUID.fromString("5e000000-0012-4000-8000-000000000009");
    private static final UUID LOGO = UUID.fromString("5e000000-0013-4000-8000-000000000001");
    private static final UUID ICON = UUID.fromString("5e000000-0013-4000-8000-000000000002");
    private static final String FOREIGN = "<IF:b>foreign</IF>";
    private static final EditorialScope.Grants A = new EditorialScope.Grants(false, Set.of("a"));
    private static final EditorialScope.Grants AB = new EditorialScope.Grants(false, Set.of("a", "b"));

    private static Faction faction(final String name, final String system, final String text, final UUID logo,
                                   final UUID icon, final String... products) {
        return new Faction(ID, "syn-faction", name, null, Set.of(products), "Syn Cosm", system, text, logo, null, icon);
    }

    @Test
    void isAProductBoundEntryOfTheAreaFactionWithItsOwnSlug() {
        var entry = faction("Another Name", null, "text", null, null, "a");

        assertThat(entry.entityType()).isEqualTo(EntityType.FACTION);
        assertThat(entry.catalogArea()).isEqualTo(CatalogArea.FACTION);
        assertThat(entry.slug()).isEqualTo("syn-faction");
        assertThat(entry.cosmSlugs()).containsExactly("syn-cosm");
        assertThat(entry.productCodexIds()).containsExactly("a");
        assertThat(new Faction(ID, "x1", "X", null, null, null, null, null, null, null, null).cosmSlugs()).isEmpty();
    }

    @Test
    void editorsReachOnlyFactionsWhosePublicationsTheyHold() {
        assertThat(A.allows(faction("N", "S", "text", null, null, "a"))).isTrue();
        assertThat(A.allows(faction("N", "S", "text", null, null, "a", "b"))).isFalse();
        assertThat(A.allows(faction("N", "S", FOREIGN, null, null, "a"))).isFalse();
        assertThat(A.allows(faction("N", FOREIGN, "text", null, null, "a"))).isFalse();
        assertThat(A.allows(faction(FOREIGN, "S", "text", null, null, "a"))).isFalse();
        assertThat(AB.allows(faction("N", "S", FOREIGN, null, null, "a"))).isTrue();
        assertThat(AB.allows(faction("N", "S", "text", null, null))).isFalse();
    }

    @ParameterizedTest
    @EnumSource(CatalogArea.class)
    void onlyFactionsCanBeDeleted(final CatalogArea area) {
        assertThat(area.isDeletable()).isEqualTo(area == CatalogArea.FACTION);
    }

    /** The editorial writer locks an area by its ordinal, so a new area comes last. */
    @Test
    void theAreaStandsLast() {
        assertThat(CatalogArea.values()[CatalogArea.values().length - 1]).isEqualTo(CatalogArea.FACTION);
        assertThat(CatalogArea.fromPathSegment("factions")).contains(CatalogArea.FACTION);
    }

    @Test
    void theDetailPageShowsTheLogoAndTheIcon() {
        assertThat(images(faction("Syn", null, null, LOGO, ICON, "a"))).containsExactly(
                new GalleryImage("/images/" + LOGO, "Logo of Syn", "Torg Codex"),
                new GalleryImage("/images/" + ICON, "Icon of Syn", "Torg Codex"));
        assertThat(images(faction("Syn", null, null, null, null, "a"))).isEmpty();
    }

    private static List<GalleryImage> images(final Faction faction) {
        return CatalogCategoryRegistry.forArea(CatalogArea.FACTION, Faction.class).detailSections().stream()
                .filter(ImageGallery.class::isInstance).findFirst()
                .map(section -> ((ImageGallery<Faction>) section).imagesExtractor().apply(faction)).orElseThrow();
    }

    @ParameterizedTest
    @ValueSource(strings = {"delphi-council", "aysle", "x1", "newer", "a1b2c3d4"})
    void acceptsSlugsOfTheRule(final String slug) {
        assertThat(FactionSlug.isValid(slug)).isTrue();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "a", "new", "1st", "Aysle", "with space", "a1b2c3d4-0000-4000-8000-000000000001",
            "a234567890123456789012345678901234567890123456789012345678901234"})
    void rejectsOtherValues(final String slug) {
        assertThat(FactionSlug.isValid(slug)).isFalse();
    }

    @Test
    void anImageHasOneCanonicalAddress() {
        assertThat(ImageReference.address(LOGO)).isEqualTo("/images/" + LOGO);
        assertThat(ImageReference.address(null)).isNull();
        assertThat(ImageReference.parse("/images/" + LOGO)).contains(LOGO);
        assertThat(ImageReference.parse(null)).isEmpty();
        assertThat(ImageReference.parse("/images/" + LOGO + "/")).isEmpty();
        assertThat(ImageReference.parse("https://example.org/images/" + LOGO)).isEmpty();
    }
}
