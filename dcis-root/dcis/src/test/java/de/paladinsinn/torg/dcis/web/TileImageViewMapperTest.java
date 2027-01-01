/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.support.Factions;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.Activity;
import de.paladinsinn.torg.dcis.application.port.in.ActivityType;
import de.paladinsinn.torg.dcis.application.port.in.BriefingTeaser;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.TileImageQuery;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.web.model.ActivityView;
import de.paladinsinn.torg.dcis.web.model.BriefingTileView;
import de.paladinsinn.torg.dcis.web.model.Brand;
import de.paladinsinn.torg.dcis.web.model.Frame;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The tiles of briefings and reports carry the image that {@link TileImageQuery} delivers for their ids. */
class TileImageViewMapperTest {
    private static final UUID BRIEFING = UUID.fromString("a3f10000-0000-4000-8000-0000000000b1");
    private static final UUID REPORT = UUID.fromString("a3f10000-0000-4000-8000-0000000000e1");
    private static final OffsetDateTime DATE = OffsetDateTime.parse("2026-12-24T18:00:00Z");

    private final MessageLocalizer t = TestLocalizer.create();
    private final TileImageQuery images = mock(TileImageQuery.class);
    private BriefingViewMapper briefings;
    private HomeViewMapper home;
    private Frame frame;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        CatalogReferencePort catalog = mock(CatalogReferencePort.class);
        when(catalog.factions()).thenReturn(List.of("delphi-council"));
        briefings = new BriefingViewMapper(t, new Factions(catalog, "delphi-council"), mock(HistoryQuery.class),
                new FormDates(new TorgI18nProperties()), new TileViewMapper(t), images);
        home = new HomeViewMapper(t, briefings, images);
        frame = new Frame(t, "/ctx", "delphi-council", new Brand("DCIS", null), List.of(), List.of(), true, false,
                "user", null, "/ctx/briefings", List.of());
    }

    @AfterEach
    void reset() {
        LocaleContextHolder.resetLocaleContext();
    }

    private static Activity activity(final ActivityType type, final UUID id) {
        return new Activity(type, id, "SYN", "delphi-council", DATE, null, null, false, null, null, null);
    }

    @Test
    void theActivitiesShowTheImageOfTheMissionAndOfTheReportOrNote() {
        when(images.briefingImages(List.of(BRIEFING))).thenReturn(Map.of(BRIEFING, "/images/mission"));
        when(images.reportImages(List.of(REPORT))).thenReturn(Map.of(REPORT, "/images/note"));

        var view = briefings.activities(frame, "/ctx/list", "id",
                new Page<>(List.of(activity(ActivityType.BRIEFING, BRIEFING), activity(ActivityType.REPORT, REPORT)),
                        1, 10, 2), false, false, false);

        assertThat(view.tiles()).extracting(ActivityView::imageSrc)
                .containsExactly("/ctx/images/mission", "/ctx/images/note");
    }

    @Test
    void theBriefingsOfTheHomePageShowTheImageOfTheMissionAndRenderIt() {
        when(images.briefingImages(any())).thenReturn(Map.of(BRIEFING, "/images/mission"));
        var teaser = new BriefingTeaser(BRIEFING, "SYN Mission", DATE, null, 2, null);

        BriefingTileView tile = home.briefingList(frame, new Page<>(List.of(teaser), 1, 10, 1)).tiles().getFirst();

        assertThat(tile.image().src()).isEqualTo("/ctx/images/mission");
        assertThat(render(tile)).contains("dcis-tile-image", "/ctx/images/mission");
    }

    @Test
    void aBriefingWithoutImageRendersNone() {
        var teaser = new BriefingTeaser(BRIEFING, "SYN Mission", DATE, null, 2, null);

        BriefingTileView tile = home.briefingList(frame, new Page<>(List.of(teaser), 1, 10, 1)).tiles().getFirst();

        assertThat(tile.image()).isNull();
        assertThat(render(tile)).doesNotContain("dcis-tile-image");
    }

    private String render(final BriefingTileView tile) {
        StringOutput output = new StringOutput();
        TemplateEngine.createPrecompiled(ContentType.Html)
                .render("dcis/fragments/briefingTile.jte", Map.of("tile", tile, "t", t), output);
        return output.toString();
    }
}
