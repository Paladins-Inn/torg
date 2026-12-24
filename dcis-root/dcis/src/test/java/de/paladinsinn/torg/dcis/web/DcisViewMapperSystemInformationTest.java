/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.content.systeminformation.SystemInformationBar;
import de.paladinsinn.torg.core.content.systeminformation.SystemInformationBarView;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.in.FactionQuery;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.support.Factions;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The frame carries the bar of the system information for every visitor and the admin flag for the role ADMIN only
 * (ADR-059).
 */
class DcisViewMapperSystemInformationTest {
    private final MessageLocalizer t = TestLocalizer.create();
    private DcisViewMapper mapper;
    private SystemInformationBar bar;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        CatalogReferencePort catalog = mock(CatalogReferencePort.class);
        when(catalog.factions()).thenReturn(List.of("delphi-council"));
        when(catalog.cosms()).thenReturn(List.of("core-earth"));
        mapper = new DcisViewMapper(t, new Factions(catalog, "delphi-council"), mock(FactionQuery.class),
                mock(HistoryQuery.class));
        bar = mock(SystemInformationBar.class);
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    @SuppressWarnings("unchecked")
    private void withBar(final SystemInformationBar value) {
        ObjectProvider<SystemInformationBar> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(value);
        mapper.setSystemInformation(provider);
    }

    private static MockHttpServletRequest request() {
        return new MockHttpServletRequest("GET", "/");
    }

    @Test
    void everyVisitorGetsTheBarOfTheLanguageOfThePage() {
        var view = new SystemInformationBarView("<p>Maintenance</p>", "en");
        when(bar.forLocale(Locale.UK)).thenReturn(Optional.of(view));
        withBar(bar);

        assertThat(mapper.frame(request(), OperativeCaller.anonymous(), "delphi-council").systemInformation())
                .isSameAs(view);
        assertThat(mapper.frame(request(), new OperativeCaller("synthetic", Set.of("PLAYER")), "delphi-council")
                .systemInformation()).isSameAs(view);
    }

    @Test
    void withoutAMessageTheBarOrTheFunctionTheFrameHasNoBar() {
        when(bar.forLocale(Locale.UK)).thenReturn(Optional.empty());
        withBar(bar);
        assertThat(mapper.frame(request(), OperativeCaller.anonymous(), "delphi-council").systemInformation())
                .isNull();

        withBar(null);
        assertThat(mapper.frame(request(), OperativeCaller.anonymous(), "delphi-council").systemInformation())
                .isNull();

        // the function is off: the provider has no bar, or was never injected
        mapper.setSystemInformation(null);
        assertThat(mapper.frame(request(), OperativeCaller.anonymous(), "delphi-council").systemInformation())
                .isNull();
    }

    @Test
    void onlyTheRoleAdminSeesTheAdminMenu() {
        assertThat(mapper.frame(request(), new OperativeCaller("synthetic", Set.of("ADMIN")), "delphi-council")
                .admin()).isTrue();
        for (String role : List.of("ORGA", "JUDGE", "PLAYER")) {
            assertThat(mapper.frame(request(), new OperativeCaller("synthetic", Set.of(role)), "delphi-council")
                    .admin()).as(role).isFalse();
        }
        assertThat(mapper.frame(request(), OperativeCaller.anonymous(), "delphi-council").admin()).isFalse();
    }
}
