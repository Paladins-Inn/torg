/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.cen.domain.event.ArticleChanged;
import de.paladinsinn.torg.cen.domain.event.ArticlesDeleted;
import de.paladinsinn.torg.cen.web.WebTestTexts;
import de.paladinsinn.torg.core.application.message.UserToastRequested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** The toast of every change of an article, with its text in the bundles (ADR-024, ADR-065). */
class ArticleToastListenerTest {
    private final List<Object> published = new ArrayList<>();
    private final ArticleToastListener listener = new ArticleToastListener(published::add, WebTestTexts.texts());

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            SAVED               | The article is saved.                              | Der Artikel ist gespeichert.
            VARIANT_DELETED     | The text in this language is deleted.              | Der Text in dieser Sprache ist gelöscht.
            IMAGE_ADDED         | The image is added.                                | Das Bild ist hinzugefügt.
            IMAGE_REMOVED       | The image is removed.                              | Das Bild ist entfernt.
            RELEASED            | The article is released and appears on the main page. | Der Artikel ist veröffentlicht und erscheint auf der Hauptseite.
            WITHDRAWN           | The article is withdrawn.                          | Der Artikel ist zurückgezogen.
            NOTICE_ACKNOWLEDGED | The notice is removed.                             | Der Hinweis ist entfernt.
            """)
    void everyChangeHasItsToast(final ArticleChanged.Change change, final String english, final String german) {
        listener.on(new ArticleChanged(new UUID(0, 1), change));

        assertThat(published).singleElement().isInstanceOfSatisfying(UserToastRequested.class, toast -> {
            assertThat(toast.severity()).isEqualTo(UserToastRequested.Severity.SUCCESS);
            assertThat(listener.text(toast.code(), toast.arguments(), Locale.UK)).contains(english);
            assertThat(listener.text(toast.code(), toast.arguments(), Locale.GERMANY)).contains(german);
        });
    }

    @Test
    void theCodesOfOtherModulesAreLeftToThem() {
        assertThat(listener.text("system-information.notice.saved", List.of(), Locale.UK)).isEmpty();
        assertThat(listener.text(ArticleToastListener.UNSAVED, List.of(), Locale.UK))
                .contains("Your text in the form is not saved yet.");
    }

    @Test
    void aDeletionHasOneToastWithTheNumberOfTheArticles() {
        listener.on(new ArticlesDeleted(3));

        assertThat(published).singleElement().isInstanceOfSatisfying(UserToastRequested.class, toast -> {
            assertThat(toast.severity()).isEqualTo(UserToastRequested.Severity.SUCCESS);
            assertThat(listener.text(toast.code(), toast.arguments(), Locale.UK)).contains("Deleted articles: 3.");
            assertThat(listener.text(toast.code(), toast.arguments(), Locale.GERMANY)).contains("Gelöschte Artikel: 3.");
        });
    }
}
