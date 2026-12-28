/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** The consent of the handler to the naming of an operative in the domain of Core Earth News (ADR-041, ADR-065). */
class OperativeConsentTest {
    private static final Instant NOW = Instant.parse("2026-12-28T10:00:00Z");
    private static final UUID ID = UUID.fromString("0a000000-0000-4000-8000-00000000000a");
    private static final SourceRef OPERATIVE = new SourceRef(SourceKind.OPERATIVE, ID);
    private static final SourceRef MISSION = new SourceRef(SourceKind.MISSION, UUID.randomUUID());

    private static SourceObject.SourceObjectBuilder operative() {
        return SourceObject.builder().ref(OPERATIVE).version(3).name("Syn Runner").summary("Syn text").xp(12)
                .imageUrl("https://dcis.example/images/1").factions(Set.of("syn-alpha")).created(NOW);
    }

    @Test
    void withoutAConsentTheCopyHasNoPublishableData() {
        for (Boolean consent : new Boolean[] {null, false}) {
            SourceObject copy = operative().newsConsent(consent).build();
            assertThat(copy.isUsable()).isFalse();
            assertThat(copy.newsConsent()).isFalse();
            assertThat(copy.name()).isNull();
            assertThat(copy.summary()).isNull();
            assertThat(copy.xp()).isNull();
            assertThat(copy.imageUrl()).isNull();
            assertThat(copy.version()).isEqualTo(3);
            assertThat(copy.factions()).containsExactly("syn-alpha");
            assertThat(copy.created()).isEqualTo(NOW);
            assertThat(copy.isLinkableFor(Set.of("syn-alpha"), NOW)).isFalse();
        }
        SourceObject allowed = operative().newsConsent(true).build();
        assertThat(allowed.name()).isEqualTo("Syn Runner");
        assertThat(allowed.isLinkableFor(Set.of("syn-alpha"), NOW)).isTrue();
        assertThat(allowed.fingerprint()).isNotEqualTo(operative().build().fingerprint());
        assertThat(SourceObject.builder().ref(MISSION).name("Syn Mission").build().isUsable())
                .as("other kinds need no consent").isTrue();
    }

    private static Article article(final SourceRef source, final String... texts) {
        Article article = Article.draft(UUID.randomUUID(), "syn-alpha", source,
                new ArticleVariant("en", "Title", "Teaser", texts[0]), NOW);
        return texts.length == 1 ? article
                : article.toBuilder().variants(Map.of("en", article.variants().get("en"),
                        "de", new ArticleVariant("de", "Titel", texts[1], "Text"))).build();
    }

    @Test
    void theLinksOfEveryLanguageCount() {
        assertThat(article(MISSION, "no link").namedOperatives()).isEmpty();
        assertThat(article(MISSION, "text").withLinkedOperatives(Set.of(OPERATIVE)).namedOperatives())
                .containsExactly(OPERATIVE);
        assertThat(article(MISSION, "text").withLinkedOperatives(Set.of(OPERATIVE)).toBuilder().linkedOperatives(null)
                .build().linkedOperatives()).isEmpty();
        assertThat(article(OPERATIVE, "text").namedOperatives()).containsExactly(OPERATIVE);
        assertThat(article(OPERATIVE, "text").linkedOperatives()).isEmpty();
    }

    @Test
    void onlyThePseudonymisationReplacesTheNoticeOfTheConsent() {
        Article noticed = article(OPERATIVE, "text").noticed(SourceNotice.SOURCE_CONSENT_ENDED, NOW);
        assertThat(noticed.noticed(SourceNotice.SOURCE_CHANGED, NOW).notice())
                .isEqualTo(SourceNotice.SOURCE_CONSENT_ENDED);
        assertThat(noticed.noticed(SourceNotice.SOURCE_DELETED, NOW).notice())
                .isEqualTo(SourceNotice.SOURCE_CONSENT_ENDED);
        Article removed = noticed.noticed(SourceNotice.SOURCE_PSEUDONYMIZED, NOW);
        assertThat(removed.notice()).isEqualTo(SourceNotice.SOURCE_PSEUDONYMIZED);
        assertThat(removed.noticed(SourceNotice.SOURCE_CONSENT_ENDED, NOW).notice())
                .isEqualTo(SourceNotice.SOURCE_PSEUDONYMIZED);
        assertThat(new ArticleRuleException(ArticleRuleException.LINK_CONSENT, List.of(OPERATIVE)).getOperatives())
                .containsExactly(OPERATIVE);
    }

    @Test
    void aReturnedConsentTellsWhatTheNoticeHid() {
        Article draft = article(MISSION, "text").noticed(SourceNotice.SOURCE_CONSENT_ENDED, NOW);
        assertThat(draft.consentReturned(false, NOW.plusSeconds(1)).notice()).as("rendered again").isNull();
        assertThat(draft.consentReturned(true, NOW).notice()).isEqualTo(SourceNotice.SOURCE_DELETED);
        Article released = draft.toBuilder().state(ArticleState.RELEASED).build();
        assertThat(released.consentReturned(false, NOW.plusSeconds(1))).satisfies(article -> {
            assertThat(article.notice()).isEqualTo(SourceNotice.SOURCE_CHANGED);
            assertThat(article.modified()).isEqualTo(NOW.plusSeconds(1));
            assertThat(article.state()).isEqualTo(ArticleState.RELEASED);
        });
        assertThat(released.consentReturned(true, NOW).notice()).isEqualTo(SourceNotice.SOURCE_DELETED);
    }

    @Test
    void theCopyRemembersWhenTheConsentEnded() {
        SourceObject allowed = operative().newsConsent(true).build();
        SourceObject refused = operative().newsConsent(false).build();
        SourceRecord first = new SourceRecord(allowed, NOW);
        assertThat(first.consentEnded()).isNull();
        SourceRecord ended = first.next(refused, NOW.plusSeconds(1));
        assertThat(ended.consentEnded()).isEqualTo(ended.received()).isEqualTo(NOW.plusSeconds(1));
        assertThat(ended.next(refused, NOW.plusSeconds(2))).isEqualTo(
                new SourceRecord(refused, NOW.plusSeconds(2), NOW.plusSeconds(1)));
        assertThat(ended.next(allowed, NOW.plusSeconds(3)).consentEnded()).isNull();
    }
}
