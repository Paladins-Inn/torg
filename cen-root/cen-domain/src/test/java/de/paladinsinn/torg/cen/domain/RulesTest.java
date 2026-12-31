/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The variants, the faction catalogue, the editor scope, and the link rules (ADR-065).
 */
class RulesTest {
    private static final UUID ID = UUID.fromString("30000000-0000-4000-8000-000000000001");

    @Test
    void aVariantChecksLanguageAndLengths() {
        ArticleVariant empty = new ArticleVariant("de", null, null, null);
        assertThat(empty.title()).isEmpty();
        assertThat(empty.isComplete()).isFalse();
        assertThat(new ArticleVariant("en", "a", "b", "c").isComplete()).isTrue();
        assertThat(new ArticleVariant("en", "a", "", "c").isComplete()).isFalse();
        assertThat(new ArticleVariant("en", "a", "b", " ").isComplete()).isFalse();

        assertThatThrownBy(() -> new ArticleVariant("xx", "a", "b", "c")).isInstanceOf(ArticleRuleException.class)
                .extracting("code").isEqualTo(ArticleRuleException.LANGUAGE);
        assertThatThrownBy(() -> new ArticleVariant("en", "x".repeat(201), "b", "c"))
                .isInstanceOf(ArticleRuleException.class).extracting("code").isEqualTo(ArticleRuleException.TOO_LONG);
        assertThatThrownBy(() -> new ArticleVariant("en", "a", "x".repeat(2001), "c"))
                .isInstanceOf(ArticleRuleException.class);
        assertThatThrownBy(() -> new ArticleVariant("en", "a", "b", "x".repeat(50001)))
                .isInstanceOf(ArticleRuleException.class);
    }

    @Test
    void aFittedVariantCutsLongTexts() {
        ArticleVariant fitted = ArticleVariant.fitted("en", "x".repeat(300), "y".repeat(3000), null);

        assertThat(fitted.title()).hasSize(ArticleVariant.MAX_TITLE);
        assertThat(fitted.teaser()).hasSize(ArticleVariant.MAX_TEASER);
        assertThat(fitted.text()).isEmpty();
        assertThat(ArticleVariant.fitted("en", "a", "b", "c").title()).isEqualTo("a");
    }

    @Test
    void theLanguagesAreKnownByTheirCodes() {
        assertThat(Arrays.stream(ArticleLanguage.values()).map(ArticleLanguage::code))
                .containsExactly("en", "de", "fr", "es");
        assertThat(ArticleLanguage.of("fr")).contains(ArticleLanguage.FR);
        assertThat(ArticleLanguage.of(null)).isEmpty();
    }

    @Test
    void aVeryLongSlugIsCheckedWithoutADeepStack() {
        String longSlug = "a" + "-a".repeat(100_000);

        assertThat(new FactionCatalogue(List.of(longSlug, "delphi-council")).contains(longSlug)).isTrue();
        assertThatThrownBy(() -> new FactionCatalogue(List.of(longSlug + "-", "delphi-council")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theCatalogueNeedsTheDelphiCouncilAndValidSlugs() {
        FactionCatalogue catalogue = new FactionCatalogue(List.of("synthetic-faction", "delphi-council",
                "delphi-council"));

        assertThat(catalogue.slugs()).containsExactly("synthetic-faction", "delphi-council");
        assertThat(catalogue.contains("delphi-council")).isTrue();
        assertThat(catalogue.contains("other")).isFalse();
        assertThat(catalogue.contains(null)).isFalse();
        assertThatThrownBy(() -> new FactionCatalogue(List.of("synthetic-faction")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new FactionCatalogue(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new FactionCatalogue(List.of("delphi-council", "Bad Slug")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new FactionCatalogue(Arrays.asList("delphi-council", null)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void decisionPointsGetADraftForEveryFactionAndOthersForTheirListedFactions() {
        FactionCatalogue catalogue = new FactionCatalogue(List.of("delphi-council", "synthetic-faction", "third"));
        SourceObject point = SourceObject.builder().ref(new SourceRef(SourceKind.DECISION_POINT, ID))
                .factions(Set.of("third")).build();
        SourceObject mission = SourceObject.builder().ref(new SourceRef(SourceKind.MISSION, ID))
                .factions(Set.of("third", "unknown", "delphi-council")).build();

        assertThat(catalogue.draftFactions(point)).containsExactly("delphi-council", "synthetic-faction", "third");
        assertThat(catalogue.draftFactions(mission)).containsExactly("delphi-council", "third");
    }

    @Test
    void anEditorEditsTheFactionsOfTheRoles() {
        EditorCaller all = new EditorCaller(null, true, null);
        EditorCaller one = new EditorCaller(UUID.randomUUID(), false, Set.of("synthetic-faction"));
        EditorCaller none = new EditorCaller(null, false, Set.of());

        assertThat(all.mayEdit("any")).isTrue();
        assertThat(all.isEditor()).isTrue();
        assertThat(one.mayEdit("synthetic-faction")).isTrue();
        assertThat(one.mayEdit("delphi-council")).isFalse();
        assertThat(one.isEditor()).isTrue();
        assertThat(none.isEditor()).isFalse();
        assertThat(all.factions()).isEmpty();
    }

    @Test
    void dcisLinksPointToThePagesOfTheObjects() {
        LinkPolicy links = new LinkPolicy("https://dcis.example.org/", "https://codex.example.org/codex");

        assertThat(Arrays.stream(SourceKind.values()).map(kind -> links.dcisUrl(new SourceRef(kind, ID))))
                .containsExactly("https://dcis.example.org/notes-to-operatives/" + ID,
                        "https://dcis.example.org/missions/" + ID, "https://dcis.example.org/history/" + ID,
                        "https://dcis.example.org/reports/" + ID, "https://dcis.example.org/briefings/" + ID,
                        "https://dcis.example.org/operative/" + ID, "https://dcis.example.org/debriefs/" + ID);
    }

    @Test
    void codexLinksMustLieBelowTheBaseUrl() {
        LinkPolicy links = new LinkPolicy("http://dcis.example.org", "https://codex.example.org/codex/");

        assertThat(links.isCodexLink("https://codex.example.org/codex")).isTrue();
        assertThat(links.isCodexLink(" https://CODEX.example.org:443/codex/catalog/x ")).isTrue();
        assertThat(links.isCodexLink("HTTPS://codex.example.org/codex/a")).isTrue();
        assertThat(links.isCodexLink("https://codex.example.org/codexx")).isFalse();
        assertThat(links.isCodexLink("https://codex.example.org/other")).isFalse();
        assertThat(links.isCodexLink("http://codex.example.org/codex")).isFalse();
        assertThat(links.isCodexLink("https://codex.example.org:8443/codex")).isFalse();
        assertThat(links.isCodexLink("https://evil.example.org/codex")).isFalse();
        assertThat(links.isCodexLink("https://user@codex.example.org/codex")).isFalse();
        assertThat(links.isCodexLink("javascript:alert(1)")).isFalse();
        assertThat(links.isCodexLink("/codex/relative")).isFalse();
        assertThat(links.isCodexLink("https:/codex/no-host")).isFalse();
        assertThat(links.isCodexLink("https://codex.example.org/co dex")).isFalse();
        assertThat(links.isCodexLink(null)).isFalse();

        LinkPolicy root = new LinkPolicy("http://dcis.example.org:8080", "http://codex.example.org");
        assertThat(root.isCodexLink("http://codex.example.org")).isTrue();
        assertThat(root.isCodexLink("http://codex.example.org:80/x")).isTrue();
        assertThat(root.dcisUrl(new SourceRef(SourceKind.MISSION, ID)))
                .isEqualTo("http://dcis.example.org:8080/missions/" + ID);
    }

    @Test
    void theBaseUrlsMustBeAbsoluteHttpUrls() {
        assertThatThrownBy(() -> new LinkPolicy(null, "https://codex.example.org"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new LinkPolicy("ftp://dcis.example.org", "https://codex.example.org"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new LinkPolicy("https:/no-host", "https://codex.example.org"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new LinkPolicy("https://dcis.example.org", "bad url"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
