/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceNotice;
import de.paladinsinn.torg.cen.domain.SourceObject;
import de.paladinsinn.torg.cen.domain.SourceRecord;
import de.paladinsinn.torg.cen.domain.SourceRef;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** The links of the articles that were stored before their links were (ADR-065). */
class ArticleLinkServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-28T12:00:00Z");
    private static final SourceRef HERO = new SourceRef(SourceKind.OPERATIVE, new UUID(9, 1));

    private final InMemoryStores.Articles articles = new InMemoryStores.Articles();
    private final InMemoryStores.Sources sources = new InMemoryStores.Sources();
    private final ArticleLinkService service = new ArticleLinkService(articles, sources, InMemoryStores.LINKS,
            Clock.fixed(NOW, ZoneOffset.UTC));

    private Article unread(final String text) {
        Article article = articles.put(Article.draft(UUID.randomUUID(), "syn-alpha",
                new SourceRef(SourceKind.MISSION, UUID.randomUUID()), new ArticleVariant("en", "SYN", "SYN", text),
                NOW.minusSeconds(60)));
        articles.unread.add(article.id());
        return article;
    }

    private Article stored(final Article article) {
        return articles.findById(article.id()).orElseThrow();
    }

    @Test
    void theLinksAreReadOnceAndALinkWithoutAConsentGivesTheNotice() {
        Article plain = unread("SYN");
        Article linking = unread("[x](/operative/" + HERO.id() + ")");
        assertThat(service.findUnread()).containsExactlyInAnyOrder(plain.id(), linking.id());

        assertThat(service.readLinks(plain.id())).isTrue();
        assertThat(service.readLinks(linking.id())).isTrue();
        assertThat(service.readLinks(linking.id())).as("another replica").isFalse();

        assertThat(service.findUnread()).isEmpty();
        assertThat(stored(plain).notice()).isNull();
        assertThat(stored(plain).modified()).as("the expiry counts on").isEqualTo(plain.modified());
        assertThat(stored(linking).linkedOperatives()).containsExactly(HERO);
        assertThat(stored(linking).notice()).isEqualTo(SourceNotice.SOURCE_CONSENT_ENDED);
    }

    @Test
    void aLinkWithAConsentNeedsNoNotice() {
        sources.save(new SourceRecord(SourceObject.builder().ref(HERO).newsConsent(true).build(), NOW));
        Article linking = unread("[x](/operative/" + HERO.id() + ")");
        service.readLinks(linking.id());
        assertThat(stored(linking).linkedOperatives()).containsExactly(HERO);
        assertThat(stored(linking).notice()).isNull();
    }
}
