/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.FactionQuery;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.support.Factions;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.Brand;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.OperativeTilesView;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The tiles of the Handler tab of a user profile: the tiles of the operative list with a paging of their own.
 */
class DcisViewMapperHandlerTest {
    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 1, 10, 30, 0, 0, ZoneOffset.UTC);
    private static final String URL = "/ctx/user-profile/90000000-0000-4000-8000-000000000001/operatives";

    private final MessageLocalizer t = TestLocalizer.create();
    private DcisViewMapper mapper;
    private Frame frame;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        CatalogReferencePort catalog = mock(CatalogReferencePort.class);
        when(catalog.factions()).thenReturn(List.of("delphi-council"));
        when(catalog.cosms()).thenReturn(List.of("core-earth"));
        mapper = new DcisViewMapper(t, new Factions(catalog, "delphi-council"), mock(FactionQuery.class),
                mock(HistoryQuery.class));
        frame = new Frame(t, "/ctx", "delphi-council", new Brand("DCIS", null), List.of(), List.of(), true, false,
                "test-player-a", null, "/ctx/user-profile", List.of());
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    private static Operative operative(final String name) {
        return Operative.builder().id(UUID.randomUUID()).faction("delphi-council").name(name).cosm("core-earth")
                .created(NOW).modified(NOW).build();
    }

    @Test
    void theOperativesShowAsTilesWithThePagingOfTheFragment() {
        Operative one = operative("Jane-Doe");

        OperativeTilesView view = mapper.handlerOperatives(frame, URL, new Page<>(List.of(one), 1, 1, 3));

        assertThat(view.t()).isSameAs(t);
        assertThat(view.tiles()).singleElement().satisfies(tile -> {
            assertThat(tile.name()).isEqualTo("Jane-Doe");
            assertThat(tile.url()).isEqualTo(frame.operativeUrl(one.getId()));
        });
        assertThat(view.paging().page()).isEqualTo(2);
        assertThat(view.paging().pages()).isEqualTo(3);
        assertThat(view.paging().previousUrl()).isEqualTo(URL + "?page=1");
        assertThat(view.paging().nextUrl()).isEqualTo(URL + "?page=3");
    }

    @Test
    void aProfileWithoutOperativesHasNoTiles() {
        OperativeTilesView view = mapper.handlerOperatives(frame, URL, new Page<>(List.of(), 0, 20, 0));

        assertThat(view.tiles()).isEmpty();
        assertThat(view.paging().pages()).isEqualTo(1);
        assertThat(view.paging().previousUrl()).isNull();
        assertThat(view.paging().nextUrl()).isNull();
    }
}
