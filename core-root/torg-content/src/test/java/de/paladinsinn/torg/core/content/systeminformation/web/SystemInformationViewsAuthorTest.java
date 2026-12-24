/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation.web;

import de.paladinsinn.torg.core.content.article.ArticleRenderer;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformation;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformationPolicy;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** The view builders pass the author of the message on (ADR-059). */
class SystemInformationViewsAuthorTest {
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-24T12:00:00Z");

    private final SystemInformationViews views = new SystemInformationViews(new ArticleRenderer(),
            new SystemInformationPolicy(List.of("en"), "en", 50), new DateOnlySystemInformationFormTimes(),
            Clock.fixed(Instant.from(NOW), ZoneOffset.UTC));

    private static SystemInformation message(final String author) {
        return SystemInformation.builder().id(UUID.randomUUID()).texts(Map.of("en", "Text")).created(NOW)
                .modified(NOW).author(author).build();
    }

    @Test
    void theRowCarriesTheAuthor() {
        assertThat(views.row(message("Anna Admin"), Object::toString, "/d", "/e").author()).isEqualTo("Anna Admin");
        assertThat(views.row(message(null), Object::toString, "/d", "/e").author()).isNull();
    }

    @Test
    void theDetailCarriesTheAuthor() {
        assertThat(views.detail(message("Anna Admin"), Object::toString, "/e", "/x", "/b", null, null).author())
                .isEqualTo("Anna Admin");
    }
}
