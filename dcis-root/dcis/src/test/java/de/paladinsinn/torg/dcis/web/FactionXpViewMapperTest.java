/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionXp;
import de.paladinsinn.torg.dcis.support.Factions;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.Brand;
import de.paladinsinn.torg.dcis.web.model.FactionDetailView;
import de.paladinsinn.torg.dcis.web.model.FactionListView;
import de.paladinsinn.torg.dcis.web.model.FactionRow;
import de.paladinsinn.torg.dcis.web.model.Frame;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The XP balance of the factions in the list and on the detail page, and the form that changes it for judges, orga,
 * and admins (ADR-062).
 */
class FactionXpViewMapperTest {
    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 24, 10, 0, 0, 0, ZoneOffset.UTC);

    private final MessageLocalizer t = TestLocalizer.create();
    private final CatalogReferencePort catalog = mock(CatalogReferencePort.class);
    private FactionViewMapper mapper;
    private Frame frame;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        when(catalog.factions()).thenReturn(List.of("delphi-council"));
        mapper = new FactionViewMapper(t, mock(HistoryQuery.class), new Factions(catalog, "delphi-council"));
        frame = new Frame(t, "/ctx", "delphi-council", new Brand("DCIS", null), List.of(), List.of(), true, true,
                "judge", null, "/ctx/factions", List.of());
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    private static Faction faction(final String slug) {
        return Faction.builder().id(UUID.randomUUID()).slug(slug).name("Invented " + slug).cosm("core-earth")
                .cosmId(Faction.DEFAULT_COSM_ID).created(NOW).modified(NOW).build();
    }

    @Test
    void theListShowsTheBalanceOfEveryFaction() {
        Faction booked = faction("delphi-council");
        Faction empty = faction("invented-order");
        FactionListView list = mapper.list(frame, new Page<>(List.of(booked, empty), 0, 10, 2),
                Map.of("delphi-council", FactionXp.empty(booked.getId(), "delphi-council")
                        .withBalance(12345, Clock.systemUTC())));

        assertThat(list.rows()).extracting(FactionRow::xp).containsExactly("12,345", "0");
        assertThat(mapper.list(frame, new Page<>(List.of(booked), 0, 10, 1)).rows())
                .extracting(FactionRow::xp).containsOnlyNulls();
    }

    @Test
    void theDetailShowsTheBalanceAndOffersTheFormToJudgesOrgaAndAdmins() {
        Faction faction = faction("delphi-council");
        FactionXp account = FactionXp.empty(faction.getId(), "delphi-council").withBalance(42, Clock.systemUTC())
                .toBuilder().version(3).build();

        FactionDetailView judged = mapper.detail(frame, faction, new OperativeCaller("judge", Set.of("JUDGE")),
                account, null, List.of());
        assertThat(judged.xp().balance()).isEqualTo("42");
        assertThat(judged.xp().value()).isEqualTo("42");
        assertThat(judged.xp().version()).isEqualTo(3);
        assertThat(judged.xp().canChange()).isTrue();
        assertThat(judged.xp().action()).isEqualTo("/ctx/factions/delphi-council/xp");

        FactionDetailView handled = mapper.detail(frame, faction, new OperativeCaller("handler", Set.of("HANDLER")),
                account, "-3", List.of("error"));
        assertThat(handled.xp().canChange()).isFalse();
        assertThat(handled.xp().value()).isEqualTo("-3");
        assertThat(handled.xp().errors()).containsExactly("error");
        assertThat(mapper.detail(frame, faction, OperativeCaller.anonymous()).xp()).isNull();
    }
}
