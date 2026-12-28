/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.in.FactionQuery;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.support.Factions;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.Notice;
import de.paladinsinn.torg.dcis.web.model.Option;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The notification of the layout: the parameter {@code notice} names one of the fixed notifications, an unknown code
 * shows none, and the language switch does not carry the parameter on.
 */
class DcisViewMapperFrameTest {
    private final MessageLocalizer t = TestLocalizer.create();
    private DcisViewMapper mapper;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        CatalogReferencePort catalog = mock(CatalogReferencePort.class);
        when(catalog.factions()).thenReturn(List.of("delphi-council"));
        when(catalog.cosms()).thenReturn(List.of("core-earth"));
        mapper = new DcisViewMapper(t, new Factions(catalog, "delphi-council"), mock(FactionQuery.class),
                mock(HistoryQuery.class));
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    @Test
    void aKnownNoticeReachesTheLayoutButNotTheLanguageSwitch() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/");
        request.setParameter("notice", "login-required");
        request.setParameter("page", "2");
        request.setParameter("lang", "de");

        Frame frame = mapper.frame(request, OperativeCaller.anonymous(), "delphi-council");

        assertThat(frame.notice()).isEqualTo(Notice.LOGIN_REQUIRED);
        assertThat(frame.keptParams()).extracting(Option::value).containsExactly("page");
        assertThat(frame.loginUrl()).isEqualTo("/oauth2/authorization/sso");
    }

    @Test
    void anUnknownOrMissingNoticeShowsNone() {
        MockHttpServletRequest unknown = new MockHttpServletRequest("GET", "/");
        unknown.setParameter("notice", "<b>free text</b>");

        assertThat(mapper.frame(unknown, OperativeCaller.anonymous(), "delphi-council").notice()).isNull();
        assertThat(mapper.frame(new MockHttpServletRequest("GET", "/"), OperativeCaller.anonymous(),
                "delphi-council").notice()).isNull();
    }

    @Test
    void theFrameCarriesTheConfiguredStatusPage() {
        DcisWebProperties properties = new DcisWebProperties();
        properties.setStatusUrl("https://status.example.test/synthetic");
        mapper.setWebProperties(properties);

        Frame frame = mapper.frame(new MockHttpServletRequest("GET", "/"), OperativeCaller.anonymous(),
                "delphi-council");

        assertThat(frame.statusLink()).isEqualTo("https://status.example.test/synthetic");
    }

    @Test
    void theFrameHasNoStatusPageByDefaultOrWithoutTheConfiguration() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/");

        assertThat(mapper.frame(request, OperativeCaller.anonymous(), "delphi-council").statusLink()).isNull();

        mapper.setWebProperties(new DcisWebProperties());
        assertThat(mapper.frame(request, OperativeCaller.anonymous(), "delphi-council").statusLink()).isNull();
    }
}
