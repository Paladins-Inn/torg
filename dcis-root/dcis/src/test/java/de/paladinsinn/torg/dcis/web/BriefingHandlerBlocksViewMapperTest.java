/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.TileImageQuery;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.dcis.application.port.in.HandlerEntry;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.support.Factions;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.Brand;
import de.paladinsinn.torg.dcis.web.model.BriefingDetailView;
import de.paladinsinn.torg.dcis.web.model.BriefingHandlerBlocksView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * The page of the handler blocks of a briefing and its link on the detail page (ADR-056): the names of hidden profiles
 * stay hidden, and only the commander, a judge, or an admin gets the link.
 */
class BriefingHandlerBlocksViewMapperTest {
    private static final UUID BRIEFING = UUID.fromString("a3f10000-0000-4000-8000-0000000000b1");
    private static final UUID VISIBLE = UUID.fromString("a3f10000-0000-4000-8000-0000000000e1");
    private static final UUID HIDDEN = UUID.fromString("a3f10000-0000-4000-8000-0000000000e2");
    private static final UUID CMD = UUID.fromString("90000000-0000-4000-8000-000000000003");

    private final MessageLocalizer t = TestLocalizer.create();
    private final CatalogReferencePort catalog = new CatalogReferencePort() {
        @Override
        public List<String> factions() {
            return List.of("delphi-council");
        }

        @Override
        public List<String> cosms() {
            return List.of("core-earth");
        }

        @Override
        public Map<String, UUID> cosmIds() {
            return Map.of();
        }
    };
    private BriefingViewMapper mapper;
    private Frame frame;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        mapper = new BriefingViewMapper(t, new Factions(catalog, "delphi-council"), mock(HistoryQuery.class),
                new FormDates(new TorgI18nProperties()), new TileViewMapper(t), mock(TileImageQuery.class));
        frame = new Frame(t, "/ctx", "delphi-council", new Brand("DCIS", null), List.of(), List.of(), true, false,
                "user", null, "/ctx/briefings", List.of());
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    @Test
    void theRowsNameVisibleProfilesAndTheIdOfHiddenOnes() {
        BriefingHandlerBlocksView view = mapper.handlerBlocks(frame, BRIEFING,
                List.of(new HandlerEntry(VISIBLE, "SYN Handler", List.of("SYN One", "SYN Two"))),
                List.of(new HandlerEntry(HIDDEN, null, List.of())), List.of("error"));

        assertThat(view.url()).isEqualTo(frame.briefingUrl(BRIEFING) + "/blocked-handlers");
        assertThat(view.blocked()).containsExactly(new BriefingHandlerBlocksView.HandlerRow(VISIBLE.toString(),
                "SYN Handler", "SYN One, SYN Two"));
        assertThat(view.blockable()).singleElement().satisfies(row -> {
            assertThat(row.id()).isEqualTo(HIDDEN.toString());
            assertThat(row.name()).contains(HIDDEN.toString()).isNotEqualTo(HIDDEN.toString());
            assertThat(row.operatives()).isEmpty();
        });
        assertThat(view.errors()).containsExactly("error");
    }

    @Test
    void onlyTheCommanderAJudgeOrAnAdminGetsTheLinkOfTheDetailPage() {
        Briefing briefing = Briefing.builder().id(BRIEFING).mission(UUID.randomUUID()).faction("delphi-council")
                .commander(CMD).date(OffsetDateTime.parse("2027-03-14T18:30:00Z")).location("SYN").maxOperatives(5)
                .reservedPlaces(0).build();

        assertThat(detail(briefing, new OperativeCaller("cmd", Set.of("COMMANDER"), CMD)).canBlockHandlers())
                .isTrue();
        assertThat(detail(briefing, new OperativeCaller("judge", Set.of("JUDGE"))).canBlockHandlers()).isTrue();
        assertThat(detail(briefing, new OperativeCaller("orga", Set.of("ORGA"))).canBlockHandlers()).isFalse();
    }

    private BriefingDetailView detail(final Briefing briefing, final OperativeCaller caller) {
        return mapper.briefingDetail(frame, briefing, "SYN Mission", List.of(), List.of(), Set.of(), List.of(),
                Optional.empty(), caller, List.of());
    }
}
