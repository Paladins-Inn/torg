/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.dcis.domain.model.Faction;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BrandTest {
    private static Faction faction(final String cosm, final String systemName) {
        return Faction.builder().slug("syn-faction").name("SYN").cosm(cosm).systemName(systemName).build();
    }

    @Test
    void anUnknownFactionGetsTheDefaultNameWithoutLogo() {
        assertThat(Brand.of(null, "DCIS", "/ctx")).isEqualTo(new Brand("DCIS", null));
    }

    @Test
    void aFactionWithoutSystemNameKeepsTheDefaultNameAndShowsTheLogoOfItsCosm() {
        assertThat(Brand.of(faction("living-land", null), "DCIS", "/ctx"))
                .isEqualTo(new Brand("DCIS", "/ctx/themes/dcis/icons/cosm_living_land.webp", "living-land"));
    }

    @Test
    void theSystemNameOfTheFactionReplacesTheDefaultName() {
        assertThat(Brand.of(faction("pan-pacifica", "Own System"), "DCIS", ""))
                .isEqualTo(new Brand("Own System", "/themes/dcis/icons/cosm_pan_pacifica.webp", "pan-pacifica"));
    }

    @Test
    void aCosmWithoutLogoKeepsTheTextBrand() {
        assertThat(Brand.of(faction("universal", "Own System"), "DCIS", "/ctx"))
                .isEqualTo(new Brand("Own System", null));
    }

    @Test
    void theColoursOfTheCosmFollowTheFactionOnTheBody() {
        assertThat(Brand.of(faction("tharkold", null), "DCIS", "").themeClass())
                .isEqualTo("dcis-theme dcis-cosm-tharkold");
        assertThat(Brand.of(faction("universal", null), "DCIS", "").themeClass()).isEqualTo("dcis-theme");
        assertThat(Brand.of(null, "DCIS", "").themeClass()).isEqualTo("dcis-theme");
        assertThat(new Brand("DCIS", null).themeClass()).isEqualTo("dcis-theme");
    }

    @Test
    void logosExistOnlyForTheKnownCosms() {
        assertThat(CosmBadge.logoFile("nile-empire")).isEqualTo("cosm_nile_empire.webp");
        assertThat(CosmBadge.logoFile("atlantis")).isNull();
        assertThat(CosmBadge.logoFile(null)).isNull();
    }
}
