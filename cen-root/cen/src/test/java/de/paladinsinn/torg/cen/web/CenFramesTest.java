/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import de.paladinsinn.torg.cen.application.port.in.NewsQuery;
import de.paladinsinn.torg.cen.domain.FactionCatalogue;
import de.paladinsinn.torg.cen.security.EditorCallerFactory;
import de.paladinsinn.torg.core.content.article.ArticleRenderer;
import de.paladinsinn.torg.core.content.systeminformation.SystemInformationBar;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformation;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformationStatus;
import de.paladinsinn.torg.core.security.web.OwnProfiles;
import org.junit.jupiter.api.Test;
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
 * The frame of the pages (ADR-044, ADR-065): the faction navigation, the language bar with the kept faction, and the
 * design class of the faction.
 */
class CenFramesTest {
    private static final List<String> FACTIONS = List.of("delphi-council", "synthetic-faction");

    /** The bar of a current message with a text in English and German. */
    private static final SystemInformationBar BAR = new SystemInformationBar(() -> Optional.of(SystemInformation
            .builder().id(new UUID(0, 1)).status(SystemInformationStatus.CURRENT)
            .texts(Map.of("en", "SYN maintenance", "de", "SYN Wartung")).build()), new ArticleRenderer(), "en",
            Duration.ofSeconds(30), Clock.systemUTC());

    private static CenFrames frames(final List<Locale> supported) {
        NewsQuery news = mock(NewsQuery.class);
        when(news.factions()).thenReturn(FACTIONS);
        return new CenFrames(news, WebTestTexts.texts(supported), BAR,
                new AccountMenus(new EditorCallerFactory(new FactionCatalogue(FACTIONS)), mock(OwnProfiles.class)));
    }

    private static MockHttpServletRequest request(final String uri) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/cen" + uri);
        request.setContextPath("/cen");
        return request;
    }

    @Test
    void theMainPageOfAFactionMarksItsLinkAndKeepsTheFactionInTheLanguageLinks() {
        MockHttpServletRequest request = request("/");
        request.setParameter("faction", "synthetic-faction");

        CenFrame frame = frames(List.of(Locale.UK, Locale.GERMAN)).frame(request, Locale.GERMAN, "Titel",
                "synthetic-faction", true);

        assertThat(frame.themeClass()).isEqualTo("cen-faction-synthetic-faction");
        assertThat(frame.homeUrl()).isEqualTo("/cen/?faction=synthetic-faction");
        assertThat(frame.title()).isEqualTo("Titel");
        assertThat(frame.withTitle("Other").title()).isEqualTo("Other");
        assertThat(frame.factions()).extracting(FactionLink::href, FactionLink::current).containsExactly(
                org.assertj.core.groups.Tuple.tuple("/cen/?faction=delphi-council", false),
                org.assertj.core.groups.Tuple.tuple("/cen/?faction=synthetic-faction", true));
        assertThat(frame.factions().getFirst().label()).isEqualTo("Delphi Council");
        assertThat(frame.languages()).extracting(LanguageLink::tag, LanguageLink::label, LanguageLink::href,
                LanguageLink::flagUrl, LanguageLink::current).containsExactly(
                org.assertj.core.groups.Tuple.tuple("en", "English", "/cen/?faction=synthetic-faction&lang=en",
                        "/cen/torg/flags/gb.svg", false),
                org.assertj.core.groups.Tuple.tuple("de", "Deutsch", "/cen/?faction=synthetic-faction&lang=de",
                        "/cen/torg/flags/de.svg", true));
    }

    @Test
    void anotherPageMarksNoFactionDropsAnUnknownFactionAndShowsTheNameOfALanguageWithoutFlag() {
        MockHttpServletRequest request = request("/news/1");
        request.setParameter("faction", "unknown");

        CenFrame frame = frames(List.of(Locale.UK, Locale.ITALIAN)).frame(request, Locale.ITALIAN, "Notizia", null,
                false);

        assertThat(frame.faction()).isEqualTo("delphi-council");
        assertThat(frame.factions()).noneMatch(FactionLink::current);
        assertThat(frame.languages().getLast()).isEqualTo(
                new LanguageLink("it", "Italiano", "/cen/news/1?lang=it", null, true));
    }

    @Test
    void aPageThatAnswersAFormLeadsToAnotherAddressInTheLanguageLinks() {
        CenFrame frame = frames(List.of(Locale.UK)).frame(request("/editor/articles/1/save"), Locale.UK, "Edit",
                "synthetic-faction", "/editor/articles/1", java.util.Map.of("language", "fr"));

        assertThat(frame.languages()).extracting(LanguageLink::href)
                .containsExactly("/cen/editor/articles/1?language=fr&lang=en");
        assertThat(frame.factions()).noneMatch(FactionLink::current);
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

        CenFrame german = frames.frame(request("/"), Locale.GERMAN, "Titel", null, true);
        assertThat(german.bar().html()).contains("SYN Wartung");
        assertThat(german.withTitle("Other").bar()).isEqualTo(german.bar());
        assertThat(german.account()).isNull();
        // a language without a text of its own shows the default language
        assertThat(frames.frame(request("/"), Locale.FRENCH, "Titre", null, true).bar().language()).isEqualTo("en");
    }
}
