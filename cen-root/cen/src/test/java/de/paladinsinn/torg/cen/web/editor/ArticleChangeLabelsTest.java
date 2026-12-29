/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.cen.application.port.in.ArticleHistoryQuery.Change;
import de.paladinsinn.torg.cen.application.port.in.ArticleHistoryQuery.Field;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.SourceNotice;
import de.paladinsinn.torg.cen.web.WebTestTexts;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Locale;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Every changed field and value of an article has a text in every language (ADR-044, ADR-066).
 */
class ArticleChangeLabelsTest {
    @ParameterizedTest
    @ValueSource(strings = {"en", "de", "fr", "es"})
    void everyFieldAndEveryValueHasAText(final String language) {
        MessageLocalizer t = WebTestTexts.texts().forLocale(Locale.forLanguageTag(language));
        ArticleChangeLabels labels = new ArticleChangeLabels(t);

        for (Field field : Field.values()) {
            String plain = labels.field(ArticleChangeLabels.path(new Change(field, null, null, null)));
            assertThat(plain).isNotBlank().doesNotContain("editor.");
            assertThat(labels.field(ArticleChangeLabels.path(new Change(field, "fr", null, null))))
                    .isEqualTo(plain + " (" + t.languageName(Locale.FRENCH) + ")");
        }
        for (ArticleState state : ArticleState.values()) {
            assertThat(labels.value("STATE", state)).get().asString().isNotBlank().doesNotContain("editor.");
        }
        for (SourceNotice notice : SourceNotice.values()) {
            assertThat(labels.value("NOTICE", notice)).get().asString().isNotBlank().doesNotContain("editor.");
        }
        assertThat(labels.value("TITLE_IMAGE", new UUID(0, 1))).contains("image:00000000-0000-0000-0000-000000000001");
        assertThat(labels.value("TEXT/en", "SYN")).isEmpty();
    }
}
