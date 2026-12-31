/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import de.paladinsinn.torg.cen.application.port.in.NewsQuery;
import de.paladinsinn.torg.cen.config.CenProperties;
import de.paladinsinn.torg.cen.domain.FactionCatalogue;
import de.paladinsinn.torg.cen.security.EditorCallerFactory;
import de.paladinsinn.torg.core.content.article.ArticleRenderer;
import de.paladinsinn.torg.core.content.systeminformation.SystemInformationBar;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformation;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformationStatus;
import de.paladinsinn.torg.core.security.web.OwnProfiles;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The frame of the pages (ADR-044, ADR-065): the category navigation, the language bar with the kept faction, the
 * design class of the faction, and the page with the state of the system.
 */
class CenFramesTest {
    private static final List<String> FACTIONS = List.of("delphi-council", "synthetic-faction");

    /** The bar of a current message with a text in English and German. */
    private static final SystemInformationBar BAR = new SystemInformationBar(() -> Optional.of(SystemInformation
            .builder().id(new UUID(0, 1)).status(SystemInformationStatus.CURRENT)
            .texts(Map.of("en", "SYN maintenance", "de", "SYN Wartung")).build()), new ArticleRenderer(), "en",
            Duration.ofSeconds(30), Clock.systemUTC());

    private static CenFrames frames(final List<Locale> supported) {
        return frames(supported, "https://status.example.org/cen");
    }

    private static CenFrames frames(final List<Locale> supported, final String statusUrl) {
        CenProperties properties = new CenProperties();
        properties.setStatusUrl(statusUrl);
        NewsQuery news = mock(NewsQuery.class);
        when(news.factions()).thenReturn(FACTIONS);
        return new CenFrames(news, WebTestTexts.texts(supported), BAR,
                new AccountMenus(new EditorCallerFactory(new FactionCatalogue(FACTIONS)), mock(OwnProfiles.class)),
                properties);
    }

    private static MockHttpServletRequest request(final String uri) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/cen" + uri);
        request.setContextPath("/cen");
        return request;
    }

    @Test
    void theMainPageOfAFactionKeepsTheFactionInTheCategoryAndLanguageLinks() {
        MockHttpServletRequest request = request("/");
        request.setParameter("faction", "synthetic-faction");

        CenFrame frame = frames(List.of(Locale.UK, Locale.GERMAN)).frame(request, Locale.GERMAN, "Titel",
                "synthetic-faction");

        assertThat(frame.themeClass()).isEqualTo("cen-faction-synthetic-faction");
        assertThat(frame.homeUrl()).isEqualTo("/cen/?faction=synthetic-faction");
        assertThat(frame.title()).isEqualTo("Titel");
        assertThat(frame.withTitle("Other").title()).isEqualTo("Other");
        assertThat(frame.categories()).extracting(CategoryLink::label).containsExactly("Gerüchte",
                "Wendepunkte", "Missionen", "Berichte", "Debriefs", "Heldenhafte Agenten");
        assertThat(frame.categories()).extracting(CategoryLink::href).containsExactly(
                "/cen/category/note-to-operatives?faction=synthetic-faction",
                "/cen/category/decision-point?faction=synthetic-faction",
                "/cen/category/mission?faction=synthetic-faction", "/cen/category/report?faction=synthetic-faction",
                "/cen/category/debrief?faction=synthetic-faction", "/cen/category/operative?faction=synthetic-faction");
        assertThat(frame.categories()).noneMatch(CategoryLink::current);
        assertThat(frame.languages()).extracting(LanguageLink::tag, LanguageLink::label, LanguageLink::href,
                LanguageLink::flagUrl, LanguageLink::current).containsExactly(
                org.assertj.core.groups.Tuple.tuple("en", "English", "/cen/?faction=synthetic-faction&lang=en",
                        "/cen/torg/flags/gb.svg", false),
                org.assertj.core.groups.Tuple.tuple("de", "Deutsch", "/cen/?faction=synthetic-faction&lang=de",
                        "/cen/torg/flags/de.svg", true));
    }

    @Test
    void anotherPageMarksNoCategoryDropsAnUnknownFactionAndShowsTheNameOfALanguageWithoutFlag() {
        MockHttpServletRequest request = request("/news/1");
        request.setParameter("faction", "unknown");

        CenFrame frame = frames(List.of(Locale.UK, Locale.ITALIAN)).frame(request, Locale.ITALIAN, "Notizia", null);

        assertThat(frame.faction()).isEqualTo("delphi-council");
        assertThat(frame.categories()).noneMatch(CategoryLink::current);
        assertThat(frame.languages().getLast()).isEqualTo(
                new LanguageLink("it", "Italiano", "/cen/news/1?lang=it", null, true));
    }

    @Test
    void aPageThatAnswersAFormLeadsToAnotherAddressInTheLanguageLinks() {
        CenFrame frame = frames(List.of(Locale.UK)).frame(request("/editor/articles/1/save"), Locale.UK, "Edit",
                "synthetic-faction", "/editor/articles/1", java.util.Map.of("language", "fr"));

        assertThat(frame.languages()).extracting(LanguageLink::href)
                .containsExactly("/cen/editor/articles/1?language=fr&lang=en");
        assertThat(frame.categories()).noneMatch(CategoryLink::current);
    }

    @Test
    void onlyAFactionOfTheCatalogueIsKnown() {
        CenFrames frames = frames(List.of(Locale.UK));

        assertThat(frames.knownOrNull("synthetic-faction")).isEqualTo("synthetic-faction");
        assertThat(frames.knownOrNull("unknown")).isNull();
        assertThat(frames.knownOrNull(null)).isNull();
    }

    @Test
    void everyPageCarriesTheSystemInformationInTheLanguageOfThePageAndNoMenuForAReader() {
        CenFrames frames = frames(List.of(Locale.UK, Locale.GERMAN, Locale.FRENCH));

        CenFrame german = frames.frame(request("/"), Locale.GERMAN, "Titel", null);
        assertThat(german.bar().html()).contains("SYN Wartung");
        assertThat(german.withTitle("Other").bar()).isEqualTo(german.bar());
        assertThat(german.account()).isNull();
        // a language without a text of its own shows the default language
        assertThat(frames.frame(request("/"), Locale.FRENCH, "Titre", null).bar().language()).isEqualTo("en");
    }

    @Test
    void theFrameOfACategoryHasItsNameAndMarksItsLinkIfTheNavigationHasOne() {
        CenFrame frame = frames(List.of(Locale.UK)).frame(request("/category/mission"), Locale.UK, null, null);

        CenFrame missions = frame.withCategory("mission");
        assertThat(missions.title()).isEqualTo("Missions");
        assertThat(missions.categories()).filteredOn(CategoryLink::current).extracting(CategoryLink::area)
                .containsExactly("mission");
        assertThat(missions.statusUrl()).isEqualTo(frame.statusUrl());
        CenFrame briefings = frame.withCategory("briefing");
        assertThat(briefings.title()).isEqualTo("Briefings");
        assertThat(briefings.categories()).hasSize(6).noneMatch(CategoryLink::current);
        assertThat(briefings.categoryUrl("briefing")).isEqualTo("/cen/category/briefing?faction=delphi-council");
    }

    @Test
    void theFrameHasTheConfiguredPageWithTheStateOfTheSystem() {
        CenFrame frame = frames(List.of(Locale.UK)).frame(request("/"), Locale.UK, null, null);

        assertThat(frame.statusUrl()).isEqualTo("https://status.example.org/cen");
        assertThat(frame.withTitle("Other").statusUrl()).isEqualTo(frame.statusUrl());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  "})
    void withoutAConfiguredPageTheFrameHasNoStatusUrl(final String url) {
        assertThat(frames(List.of(Locale.UK), url).frame(request("/"), Locale.UK, null, null).statusUrl()).isNull();
    }
}
