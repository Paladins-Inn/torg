/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.support;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SupportTest {
    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    @Test
    void portraitUrlsGetTheContextPathOnlyForUploadedImages() {
        assertThat(PortraitUrls.resolve("/images/abc", "/operatives")).isEqualTo("/operatives/images/abc");
        assertThat(PortraitUrls.resolve("https://example.org/a.png", "/operatives"))
                .isEqualTo("https://example.org/a.png");
        assertThat(PortraitUrls.resolve(null, "/operatives")).isNull();
    }

    @Test
    void portraitUrlsLoseTheContextPathAgain() {
        assertThat(PortraitUrls.relativize("/operatives/images/abc", "/operatives")).isEqualTo("/images/abc");
        assertThat(PortraitUrls.relativize("/images/abc", "/operatives")).isEqualTo("/images/abc");
        assertThat(PortraitUrls.relativize("/operatives/images/abc", "")).isEqualTo("/operatives/images/abc");
        assertThat(PortraitUrls.relativize("https://example.org/a.png", "/operatives"))
                .isEqualTo("https://example.org/a.png");
        assertThat(PortraitUrls.relativize(null, "/operatives")).isNull();
    }

    @Test
    void factionsMustBeConfigured() {
        CatalogReferencePort catalog = new CatalogReferencePort() {
            @Override
            public List<String> factions() {
                return List.of("delphi-council", "other");
            }

            @Override
            public List<String> cosms() {
                return List.of("core-earth");
            }
        };
        Factions factions = new Factions(catalog, "delphi-council");

        assertThat(factions.require("other")).isEqualTo("other");
        assertThat(factions.all()).containsExactly("delphi-council", "other");
        assertThat(factions.cosms()).containsExactly("core-earth");
        assertThat(factions.defaultFaction()).isEqualTo("delphi-council");
        assertThatThrownBy(() -> factions.require("nobody")).isInstanceOf(UnknownFactionException.class);
    }

    @Test
    void requestsWithoutAFactionGetTheDefaultFaction() {
        CatalogReferencePort catalog = new CatalogReferencePort() {
            @Override
            public List<String> factions() {
                return List.of("delphi-council", "other");
            }

            @Override
            public List<String> cosms() {
                return List.of("core-earth");
            }
        };
        Factions factions = new Factions(catalog, "delphi-council");

        assertThat(factions.resolve(null)).isEqualTo("delphi-council");
        assertThat(factions.resolve("other")).isEqualTo("other");
        assertThatThrownBy(() -> factions.resolve("nobody")).isInstanceOf(UnknownFactionException.class);
        assertThat(factions.isKnown("other")).isTrue();
        assertThat(factions.isKnown("nobody")).isFalse();
        assertThat(factions.isKnown(null)).isFalse();
    }

    @Test
    void violationsAreTranslatedWithTheFieldName() {
        MessageLocalizer t = TestLocalizer.create();

        LocaleContextHolder.setLocale(Locale.UK);
        assertThat(ViolationMessages.message(Violation.of("name", Violation.LENGTH, 3, 100), t))
                .isEqualTo("Name must be between 3 and 100 characters long.");

        LocaleContextHolder.setLocale(Locale.GERMAN);
        assertThat(ViolationMessages.message(Violation.of("name", Violation.REQUIRED), t))
                .isEqualTo("Name ist erforderlich.");
        assertThat(ViolationMessages.message(Violation.of("unknownField", Violation.SLUG), t))
                .startsWith("UnknownField ");
    }
}
