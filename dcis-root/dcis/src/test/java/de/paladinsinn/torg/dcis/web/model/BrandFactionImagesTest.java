/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionImage;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The logo and the favicon of a faction replace the cosm logo in the brand (ADR-042, ADR-043); without them the cosm
 * logo stays. All ids are synthetic.
 */
class BrandFactionImagesTest {
    private static final UUID LOGO = UUID.fromString("00000000-0000-4000-8000-00000000b001");
    private static final UUID FAVICON = UUID.fromString("00000000-0000-4000-8000-00000000b002");

    private static Faction.FactionBuilder faction(final String cosm) {
        return Faction.builder().slug("syn-faction").name("SYN").cosm(cosm);
    }

    @Test
    void theLogoAndTheFaviconOfTheFactionComeFirst() {
        Brand brand = Brand.of(faction("living-land").logo(new FactionImage(LOGO, null, "SYN logo"))
                .favicon(new FactionImage(FAVICON, null, null)).build(), "DCIS", "/ctx");

        assertThat(brand.logoUrl()).isEqualTo("/ctx/images/" + LOGO);
        assertThat(brand.iconUrl()).isEqualTo("/ctx/images/" + FAVICON);
        assertThat(brand.iconType()).isEqualTo("image/png");
        assertThat(brand.themeClass()).isEqualTo("dcis-theme dcis-cosm-living-land");
    }

    @Test
    void withoutFaviconTheBrowserTabKeepsTheCosmLogo() {
        Brand brand = Brand.of(faction("aysle").logo(new FactionImage(LOGO, null, null)).build(), "DCIS", "");

        assertThat(brand.logoUrl()).isEqualTo("/images/" + LOGO);
        assertThat(brand.iconUrl()).isEqualTo("/themes/dcis/icons/cosm_aysle.webp");
        assertThat(brand.iconType()).isEqualTo("image/webp");
    }

    @Test
    void withoutLogoTheBrandKeepsTheCosmLogoAndTheFaviconStillChanges() {
        Brand brand = Brand.of(faction("tharkold").favicon(new FactionImage(FAVICON, null, null)).build(), "DCIS",
                "");

        assertThat(brand.logoUrl()).isEqualTo("/themes/dcis/icons/cosm_tharkold.webp");
        assertThat(brand.iconUrl()).isEqualTo("/images/" + FAVICON);
    }

    @Test
    void aCosmWithoutLogoUsesOnlyTheImagesOfTheFaction() {
        Brand none = Brand.of(faction("universal").build(), "DCIS", "");
        Brand own = Brand.of(faction("universal").logo(new FactionImage(LOGO, null, null)).build(), "DCIS", "");

        assertThat(none.logoUrl()).isNull();
        assertThat(none.iconUrl()).isNull();
        assertThat(none.iconType()).isNull();
        assertThat(own.logoUrl()).isEqualTo("/images/" + LOGO);
        assertThat(own.iconUrl()).isNull();
        assertThat(own.themeClass()).isEqualTo("dcis-theme");
    }

    @Test
    void aBrandWithACosmLogoUsesItAsFavicon() {
        assertThat(new Brand("DCIS", "/x.webp", "aysle").iconUrl()).isEqualTo("/x.webp");
        assertThat(new Brand("DCIS", "/x.webp", "aysle").iconType()).isEqualTo("image/webp");
        assertThat(new Brand("DCIS", null).iconType()).isNull();
    }
}
