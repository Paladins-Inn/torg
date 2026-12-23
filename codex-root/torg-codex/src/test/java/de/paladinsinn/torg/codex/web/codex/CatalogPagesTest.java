/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package de.paladinsinn.torg.codex.web.codex;

import de.paladinsinn.torg.codex.application.port.in.CatalogFilterCriteria;
import de.paladinsinn.torg.codex.application.port.in.CatalogFilterCriteria.PublicationFilter;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.catalog.GroupingDimension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests of the shared helpers of the reader catalog controllers: the category segment below an optional
 * context path, and the parsing of filter parameters with missing, blank, and malformed values.
 */
class CatalogPagesTest {

    @ParameterizedTest(name = "[{index}] context \"{0}\", URI \"{1}\" → \"{2}\"")
    @CsvSource(delimiter = '|', value = {
            "''     | /spells/fireball | spells",
            "/codex | /codex/spells    | spells",
            "/codex | /codexspells     | spells",
            "/other | /spells/x        | spells",
            "''     | ''               | ''",
    })
    void categorySegmentIsTheFirstSegmentBelowTheContextPath(final String contextPath, final String uri,
                                                              final String segment) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", uri);
        request.setContextPath(contextPath);

        assertThat(CatalogPages.categorySegment(request)).isEqualTo(segment);
    }

    @ParameterizedTest(name = "[{index}] HX-Request \"{0}\", HX-Target \"{1}\" → {2}")
    @CsvSource(delimiter = '|', nullValues = "null", value = {
            "true | div#catalog-results     | true",
            "true | section#catalog-results | true",
            "true | catalog-results         | true",
            "TRUE | div#catalog-results     | true",
            "true | body                    | false",
            "true | div#catalog-results-x   | false",
            "true | main#codex-main         | false",
            "true | null                    | false",
            "null | div#catalog-results     | false",
    })
    void onlyAnHtmxRequestForTheCatalogResultsIsAPartialRequest(final String hxRequest, final String hxTarget,
                                                                final boolean partial) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/spells");
        if (hxRequest != null) {
            request.addHeader("HX-Request", hxRequest);
        }
        if (hxTarget != null) {
            request.addHeader("HX-Target", hxTarget);
        }

        assertThat(CatalogPages.isPartialResultsRequest(request)).isEqualTo(partial);
    }

    @Test
    void categorySegmentWithoutContextPathUsesTheWholeUri() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/items/sword");
        request.setContextPath(null);

        assertThat(CatalogPages.categorySegment(request)).isEqualTo("items");
    }

    @Test
    void blankAndMissingFilterValuesAreIgnored() {
        MultiValueMap<String, String> params = new LinkedMultiValueMap<>();
        params.put("cosm", new ArrayList<>(Arrays.asList(null, " ", "")));
        params.put("group", List.of());
        params.put("race", new ArrayList<>(Arrays.asList(" Elf ", null)));
        params.put("tag", List.of("  "));

        CatalogFilterCriteria criteria = CatalogPages.parseCriteria(CatalogArea.PERK, params);

        assertThat(criteria.query()).isEmpty();
        assertThat(criteria.cosms()).isEmpty();
        assertThat(criteria.tags()).isEmpty();
        assertThat(criteria.groupings()).containsOnlyKeys(GroupingDimension.RACE);
        assertThat(criteria.groupings().get(GroupingDimension.RACE)).containsExactly("elf");
        assertThat(criteria.publication()).isInstanceOf(PublicationFilter.None.class);
    }

    @Test
    void anEmptyPublicationParameterIsNoFilter() {
        MultiValueMap<String, String> params = new LinkedMultiValueMap<>();
        params.put("publication", List.of());

        assertThat(CatalogPages.parseCriteria(CatalogArea.SPELL, params).publication())
                .isInstanceOf(PublicationFilter.None.class);
    }

    @Test
    void aMissingOrRepeatedPublicationValueIsInvalid() {
        MultiValueMap<String, String> missing = new LinkedMultiValueMap<>();
        missing.put("publication", new ArrayList<>(Arrays.asList((String) null)));
        MultiValueMap<String, String> repeated = new LinkedMultiValueMap<>();
        repeated.put("publication", List.of(UUID.randomUUID().toString(), UUID.randomUUID().toString()));

        assertThat(CatalogPages.parseCriteria(CatalogArea.SPELL, missing).publication())
                .isInstanceOf(PublicationFilter.Invalid.class);
        assertThat(CatalogPages.parseCriteria(CatalogArea.SPELL, repeated).publication())
                .isInstanceOf(PublicationFilter.Invalid.class);
    }

    @Test
    void aSinglePublicationUuidIsParsedAndIgnoredOutsideProductBoundAreas() {
        UUID id = UUID.fromString("0b1c2d3e-4f50-6172-8394-a5b6c7d8e9f0");
        MultiValueMap<String, String> params = new LinkedMultiValueMap<>();
        params.add("publication", " " + id + " ");

        assertThat(CatalogPages.parseCriteria(CatalogArea.SPELL, params).publication())
                .isEqualTo(new PublicationFilter.ByUuid(id));
        assertThat(CatalogPages.parseCriteria(CatalogArea.PUBLICATION, params).publication())
                .isInstanceOf(PublicationFilter.None.class);
    }
}
