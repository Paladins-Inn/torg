/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class CosmBadgeTest {
    private static final Path THEME = Path.of("src", "main", "resources", "static", "themes", "dcis");

    @Test
    void aKnownCosmGetsItsOwnClass() {
        CosmBadge badge = CosmBadge.of("living-land", "Living Land");

        assertThat(badge.label()).isEqualTo("Living Land");
        assertThat(badge.cssClass()).isEqualTo("badge badge-cosm badge-cosm-living-land");
    }

    @Test
    void anUnknownCosmGetsTheNeutralBadge() {
        assertThat(CosmBadge.of("atlantis", "Atlantis").cssClass()).isEqualTo("badge badge-cosm badge-cosm-unknown");
    }

    @Test
    void aMissingSlugGetsTheNeutralBadge() {
        assertThat(CosmBadge.of(null, "?").cssClass()).isEqualTo("badge badge-cosm badge-cosm-unknown");
    }

    @Test
    void everyKnownCosmHasARuleAndALogoInTheTheme() throws IOException {
        String css = Files.readString(THEME.resolve("dcis.css"));

        for (String slug : CosmBadge.KNOWN) {
            String icon = "icons/cosm_" + slug.replace('-', '_') + ".webp";
            assertThat(css).contains(".badge-cosm-" + slug + " {").contains("url(\"" + icon + "\")");
            assertThat(THEME.resolve(icon)).isRegularFile();
            // the logos are small copies of the originals: shown at most 28 px wide, so 128 px suffice
            assertThat(Files.size(THEME.resolve(icon))).as(icon).isLessThan(20_000);
        }
        assertThat(css).contains(".badge-cosm-unknown {");
    }
}
