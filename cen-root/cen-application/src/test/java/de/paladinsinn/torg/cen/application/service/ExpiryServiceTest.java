/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import de.paladinsinn.torg.cen.application.port.in.ExpiryCommand.ExpiryResult;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceRef;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The expiry of unedited drafts with the exception of decision points, and the retention of source copies (ADR-065).
 */
class ExpiryServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-27T12:00:00Z");
    private static final Duration EXPIRY = Duration.ofDays(30);
    private static final Duration RETENTION = Duration.ofDays(90);
    private static final ArticleVariant EN = new ArticleVariant("en", "SYN", "SYN", "SYN");

    private static Article draft(final SourceKind kind, final Instant modified) {
        return Article.draft(UUID.randomUUID(), "delphi-council", new SourceRef(kind, UUID.randomUUID()), EN,
                modified);
    }

    @Test
    void expiredDraftsGoButDecisionPointsFreshAndEditedDraftsStay() {
        InMemoryStores.Articles articles = new InMemoryStores.Articles();
        InMemoryStores.Sources sources = new InMemoryStores.Sources();
        Article expired = articles.put(draft(SourceKind.MISSION, NOW.minus(EXPIRY)));
        Article point = articles.put(draft(SourceKind.DECISION_POINT, NOW.minus(EXPIRY).minus(EXPIRY)));
        Article fresh = articles.put(draft(SourceKind.REPORT, NOW.minus(EXPIRY).plusSeconds(1)));
        Article edited = articles.put(draft(SourceKind.BRIEFING, NOW.minus(EXPIRY)).withVariant(EN, NOW.minus(EXPIRY)));

        ExpiryResult result = new ExpiryService(articles, sources, Clock.fixed(NOW, ZoneOffset.UTC), EXPIRY, RETENTION)
                .expire();

        assertThat(result).isEqualTo(new ExpiryResult(1, 1));
        assertThat(articles.articles).doesNotContainKey(expired.id())
                .containsKeys(point.id(), fresh.id(), edited.id());
        assertThat(sources.retentionEnd).isEqualTo(NOW.minus(RETENTION));
    }

    @Test
    void aDraftThatAnEditorSavesDuringTheRunStays() {
        InMemoryStores.Articles articles = new InMemoryStores.Articles() {
            @Override
            public List<Article> findUneditedDrafts() {
                List<Article> read = super.findUneditedDrafts();
                read.forEach(draft -> save(draft.withVariant(EN, NOW)));
                return read;
            }
        };
        Article expired = articles.put(draft(SourceKind.MISSION, NOW.minus(EXPIRY)));

        ExpiryResult result = new ExpiryService(articles, new InMemoryStores.Sources(),
                Clock.fixed(NOW, ZoneOffset.UTC), EXPIRY, RETENTION).expire();

        assertThat(result.drafts()).isZero();
        assertThat(articles.findById(expired.id())).get().extracting(Article::edited).isEqualTo(true);
    }
}
