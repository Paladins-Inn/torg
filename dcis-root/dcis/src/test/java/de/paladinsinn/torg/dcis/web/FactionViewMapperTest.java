/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.support.Factions;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.Brand;
import de.paladinsinn.torg.dcis.web.model.CosmBadge;
import de.paladinsinn.torg.dcis.web.model.ErrorView;
import de.paladinsinn.torg.dcis.web.model.FactionDetailView;
import de.paladinsinn.torg.dcis.web.model.FactionListView;
import de.paladinsinn.torg.dcis.web.model.FactionRow;
import de.paladinsinn.torg.dcis.web.model.Frame;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;

/**
 * The view models of the faction pages (ADR-043): display names from the catalog bundles with the table name as
 * fallback, paging, and the URLs by slug.
 */
class FactionViewMapperTest {
    private static final UUID THARKOLD = UUID.fromString("59e13c3d-c815-4c40-af50-8b788ecb43ff");
    private static final OffsetDateTime CREATED = OffsetDateTime.of(2026, 12, 1, 10, 30, 0, 0, ZoneOffset.UTC);
    private static final OffsetDateTime MODIFIED = OffsetDateTime.of(2026, 12, 2, 18, 12, 0, 0, ZoneOffset.UTC);

    private final MessageLocalizer t = TestLocalizer.create();
    private final CatalogReferencePort catalog = new CatalogReferencePort() {
        @Override
        public List<String> factions() {
            return List.of("delphi-council");
        }

        @Override
        public List<String> cosms() {
            return List.of("core-earth", "tharkold", "universal");
        }

        @Override
        public java.util.Map<String, UUID> cosmIds() {
            java.util.Map<String, UUID> ids = new java.util.LinkedHashMap<>();
            ids.put("core-earth", Faction.DEFAULT_COSM_ID);
            ids.put("tharkold", THARKOLD);
            return ids;
        }
    };
    private FactionViewMapper mapper;
    private Frame frame;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        mapper = new FactionViewMapper(t, new Factions(catalog, "delphi-council"));
        frame = new Frame(t, "/ctx", "delphi-council", new Brand("DCIS", null), List.of(), List.of(), true, true, "orga", null,
                "/ctx/factions", List.of());
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    private static Faction faction(final String slug, final String name) {
        return Faction.builder().id(UUID.fromString("a3f10000-0000-4000-8000-000000000001")).slug(slug).name(name)
                .description("Invented description.").cosm("tharkold").cosmId(THARKOLD)
                .systemName("Invented System").created(CREATED).modified(MODIFIED).build();
    }

    @Test
    void theNameIsTranslatedByTheCatalogAndFallsBackToTheTable() {
        assertThat(mapper.name(faction("delphi-council", "Name in the table"))).isEqualTo("Delphi Council");
        assertThat(mapper.name(faction("invented-order", "Invented Order of Tests")))
                .isEqualTo("Invented Order of Tests");

        LocaleContextHolder.setLocale(Locale.GERMAN);
        assertThat(mapper.name(faction("delphi-council", "Name in the table"))).isEqualTo("Delphi-Rat");
    }

    @Test
    void theListLinksTheFactionsBySlugAndPages() {
        List<Faction> factions = List.of(faction("delphi-council", "Delphi Council"),
                faction("invented-order", "Invented Order"));

        FactionListView first = mapper.list(frame, new Page<>(factions, 0, 2, 5));
        assertThat(first.rows()).containsExactly(
                new FactionRow("/ctx/factions/delphi-council", "delphi-council", "Delphi Council",
                        CosmBadge.of("tharkold", "Tharkold")),
                new FactionRow("/ctx/factions/invented-order", "invented-order", "Invented Order",
                        CosmBadge.of("tharkold", "Tharkold")));
        assertThat(first.paging().page()).isEqualTo(1);
        assertThat(first.paging().pages()).isEqualTo(3);
        assertThat(first.paging().total()).isEqualTo(5);
        assertThat(first.paging().previousUrl()).isNull();
        assertThat(first.paging().nextUrl()).isEqualTo("/ctx/factions?page=2");
        assertThat(first.frame()).isSameAs(frame);

        FactionListView last = mapper.list(frame, new Page<>(factions, 2, 2, 5));
        assertThat(last.paging().previousUrl()).isEqualTo("/ctx/factions?page=2");
        assertThat(last.paging().nextUrl()).isNull();

        FactionListView empty = mapper.list(frame, new Page<>(List.of(), 0, 2, 0));
        assertThat(empty.rows()).isEmpty();
        assertThat(empty.paging().pages()).isEqualTo(1);
    }

    @Test
    void theDetailShowsTheFactionAndWhetherItIsWithdrawn() {
        Faction faction = faction("invented-order", "Invented Order");

        FactionDetailView privileged = mapper.detail(frame, faction, new OperativeCaller("orga", Set.of("ORGA")));
        assertThat(privileged.id()).isEqualTo("a3f10000-0000-4000-8000-000000000001");
        assertThat(privileged.slug()).isEqualTo("invented-order");
        assertThat(privileged.name()).isEqualTo("Invented Order");
        assertThat(privileged.description()).isEqualTo("Invented description.");
        assertThat(privileged.cosm()).isEqualTo(CosmBadge.of("tharkold", "Tharkold"));
        assertThat(privileged.cosmId()).isEqualTo(THARKOLD.toString());
        assertThat(privileged.systemName()).isEqualTo("Invented System");
        assertThat(privileged.created()).isEqualTo(t.date(CREATED));
        assertThat(privileged.modified()).isEqualTo(t.date(MODIFIED));
        assertThat(privileged.withdrawn()).isFalse();
        assertThat(privileged.historyUrl()).isEqualTo("/ctx/factions/invented-order/history");
        assertThat(privileged.frame()).isSameAs(frame);

        assertThat(mapper.detail(frame, faction.toBuilder().withdrawn(MODIFIED).build(), OperativeCaller.anonymous())
                .withdrawn()).isTrue();
    }

    @Test
    void theErrorPageLeadsBackToTheFactions() {
        ErrorView view = mapper.error(frame, "error.not-found.title", "factions.error.forbidden");

        assertThat(view.frame()).isSameAs(frame);
        assertThat(view.title()).isEqualTo("error.not-found.title");
        assertThat(view.text()).isEqualTo("factions.error.forbidden");
        assertThat(view.backUrl()).isEqualTo("/ctx/factions");
    }

    @Test
    void theCommanderFactionsOfAViewerWhoMayChangeThemOfferEveryFaction() {
        var chosen = faction("syn-alpha", "Syn Alpha");
        var other = faction("syn-beta", "Syn Beta");

        var view = mapper.commanderFactions(java.util.List.of(chosen, other), java.util.Set.of("syn-alpha"), true,
                "/ctx/user-profile/x/commander-factions", Set.of("syn-gamma"));

        assertThat(view.editable()).isTrue();
        assertThat(view.shown()).containsExactly("syn-gamma");
        assertThat(view.url()).isEqualTo("/ctx/user-profile/x/commander-factions");
        assertThat(view.choices()).extracting(c -> c.slug(), c -> c.checked())
                .containsExactly(org.assertj.core.groups.Tuple.tuple("syn-alpha", true),
                        org.assertj.core.groups.Tuple.tuple("syn-beta", false));
    }

    @Test
    void theCommanderFactionsOfAnyoneElseListOnlyTheChosenOnes() {
        var view = mapper.commanderFactions(java.util.List.of(faction("syn-alpha", "Syn Alpha"),
                faction("syn-beta", "Syn Beta")), java.util.Set.of("syn-beta"), false, "/x", Set.of());

        assertThat(view.editable()).isFalse();
        assertThat(view.choices()).singleElement().satisfies(choice -> {
            assertThat(choice.slug()).isEqualTo("syn-beta");
            assertThat(choice.cosm().label()).isNotBlank();
        });
    }

    @Test
    void aWithdrawnFactionStaysACommanderFactionButIsNoNewChoice() {
        var kept = faction("syn-alpha", "Syn Alpha").toBuilder().withdrawn(MODIFIED).build();
        var gone = faction("syn-beta", "Syn Beta").toBuilder().withdrawn(MODIFIED).build();

        assertThat(mapper.commanderFactions(List.of(kept, gone), Set.of("syn-alpha"), true, "/x", Set.of()).choices())
                .singleElement().satisfies(choice -> assertThat(choice.slug()).isEqualTo("syn-alpha"));
    }
}
