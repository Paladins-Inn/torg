/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.dcis.support.TestLocalizer;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The language bar of the sidebar (ADR-044): one link for each language to the current page, with the kept query
 * parameters, the flag of torg-content, and the mark of the current language; and the manager flag of the frame.
 */
class FrameLanguageLinksTest {
    private static final List<Option> LANGUAGES = List.of(new Option("en", "English", true),
            new Option("de", "Deutsch", false), new Option("es", "Español", false),
            new Option("fr", "Français", false),
            new Option("x-invented", "Invented", false));

    private static Frame frame(final String currentUrl, final List<Option> kept) {
        return new Frame(TestLocalizer.create(), "/ctx", "delphi-council", new Brand("DCIS", null), List.of(),
                LANGUAGES, false, false, null, null, currentUrl, kept);
    }

    @Test
    void eachLanguageLinksTheCurrentPageWithTheKeptParameters() {
        List<LanguageLink> links = frame("/ctx/operative", List.of(new Option("q", "a&b c+d", false),
                new Option("page", "2", false))).languageLinks();

        assertThat(links).extracting(LanguageLink::href).containsExactly(
                "/ctx/operative?q=a%26b+c%2Bd&page=2&lang=en", "/ctx/operative?q=a%26b+c%2Bd&page=2&lang=de",
                "/ctx/operative?q=a%26b+c%2Bd&page=2&lang=es", "/ctx/operative?q=a%26b+c%2Bd&page=2&lang=fr",
                "/ctx/operative?q=a%26b+c%2Bd&page=2&lang=x-invented");
    }

    @Test
    void eachLanguageCarriesItsTagItsOwnNameAndTheFlagOfTorgContent() {
        List<LanguageLink> links = frame("/ctx/", List.of()).languageLinks();

        assertThat(links.get(0)).isEqualTo(new LanguageLink("en", "English", "/ctx/?lang=en",
                "/ctx/torg/flags/gb.svg", true));
        assertThat(links).extracting(LanguageLink::flagUrl).containsExactly("/ctx/torg/flags/gb.svg",
                "/ctx/torg/flags/de.svg", "/ctx/torg/flags/es.svg", "/ctx/torg/flags/fr.svg", null);
        assertThat(links).extracting(LanguageLink::current).containsExactly(true, false, false, false, false);
        assertThat(links).extracting(LanguageLink::label).containsExactly("English", "Deutsch", "Español",
                "Français", "Invented");
    }

    @Test
    void aPageWithoutUrlLinksRelativeToItself() {
        assertThat(frame(null, List.of()).languageLinks()).extracting(LanguageLink::href)
                .startsWith("?lang=en", "?lang=de");
    }

    @Test
    void theShortConstructorsTakeThePrivilegeAsManagerFlag() {
        Frame privileged = new Frame(null, "", "f", null, List.of(), List.of(), true, true, "orga", null, "/",
                List.of());
        Frame plain = new Frame(null, "", "f", null, List.of(), List.of(), true, false, "judge", null, "/", List.of(),
                Notice.NOT_FOUND);
        Frame judge = new Frame(null, "", "f", null, List.of(), List.of(), true, false, "judge", null, "/", List.of(),
                null, true);

        assertThat(privileged.manager()).isTrue();
        assertThat(plain.manager()).isFalse();
        assertThat(plain.notice()).isEqualTo(Notice.NOT_FOUND);
        assertThat(judge.manager()).isTrue();
        assertThat(Frame.OWN_USER_PROFILE).isEqualTo("/user-profile/me");
    }
}
