/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.cen.application.port.in.ArticleEditorCommand;
import de.paladinsinn.torg.cen.application.port.in.ArticleEditorQuery;
import de.paladinsinn.torg.cen.application.port.in.ArticleNotFoundException;
import de.paladinsinn.torg.cen.application.port.in.ConcurrentArticleChangeException;
import de.paladinsinn.torg.cen.application.port.in.EditorArticleView;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleRuleException;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.EditorCaller;
import de.paladinsinn.torg.cen.domain.FactionCatalogue;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceRef;
import de.paladinsinn.torg.cen.security.EditorCallerFactory;
import de.paladinsinn.torg.cen.web.CenFrame;
import de.paladinsinn.torg.cen.web.CenFrames;
import de.paladinsinn.torg.cen.web.NewsViews;
import de.paladinsinn.torg.cen.web.WebTestTexts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.web.servlet.ModelAndView;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * An article that another transaction changes or deletes while the request of an editor runs (ADR-065): the answer keeps
 * the text of the editor in every case. The page cannot reach these moments with two requests in a row.
 */
class EditorConcurrencyTest {
    private static final UUID ID = new UUID(0, 1);
    private static final Article ARTICLE = Article.draft(ID, "synthetic-faction",
            new SourceRef(SourceKind.MISSION, new UUID(0, 2)), new ArticleVariant("en", "SYN", "SYN", "SYN"),
            Instant.parse("2026-12-27T12:00:00Z"));
    private static final TestingAuthenticationToken EDITOR = new TestingAuthenticationToken("syn", "",
            "ROLE_EDITOR");

    private final ArticleEditorQuery query = mock(ArticleEditorQuery.class);
    private final ArticleEditorCommand command = mock(ArticleEditorCommand.class);
    private final EditorImages images = mock(EditorImages.class);
    private final EditorViews views = mock(EditorViews.class);
    private final CenFrames frames = mock(CenFrames.class);
    private EditorArticleController controller;
    private MockHttpServletRequest request;

    @BeforeEach
    void setUp() {
        controller = new EditorArticleController(query, command,
                new EditorCallerFactory(new FactionCatalogue(List.of("delphi-council", "synthetic-faction"))), images,
                views, mock(NewsViews.class), frames);
        CenFrame frame = new CenFrame(WebTestTexts.texts().forLocale(Locale.UK), "", null, "synthetic-faction",
                List.of(), List.of(), null, null, null);
        when(frames.frame(any(), any(), any(), any(), any(), any())).thenReturn(frame);
        when(frames.frame(any(), any(), any(), any())).thenReturn(frame);
        request = new MockHttpServletRequest();
        request.setAttribute(org.springframework.security.web.csrf.CsrfToken.class.getName(),
                new org.springframework.security.web.csrf.DefaultCsrfToken("X-CSRF-TOKEN", "_csrf", "syn"));
        request.setParameter("version", "0");
        request.setParameter("language", "en");
        request.setParameter("title", "SYN");
        request.setParameter("teaser", "SYN");
        request.setParameter("text", "SYN unsaved");
        when(query.article(any(EditorCaller.class), eq(ID)))
                .thenReturn(Optional.of(new EditorArticleView(ARTICLE, null, "https://dcis.example.org/")));
    }

    private void theSavingFailsWith(final RuntimeException failure) {
        doThrow(failure).when(command).saveContent(any(), any(), anyInt(), any(), any());
    }

    private ModelAndView save() {
        return controller.save(ID, EDITOR, request, Locale.UK);
    }

    private static void givesTheTextBack(final ModelAndView answer) {
        assertThat(answer.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(answer.getViewName()).isEqualTo(EditorArticleController.GONE);
        assertThat(((GonePage) answer.getModel().get("page")).form().text()).isEqualTo("SYN unsaved");
    }

    @Test
    void aChangeInTheSameMomentIsAConflict() {
        for (RuntimeException failure : List.of(new ConcurrentArticleChangeException(ID),
                new OptimisticLockingFailureException("SYN"), new CannotAcquireLockException("SYN"))) {
            theSavingFailsWith(failure);

            assertThat(save().getStatus()).isEqualTo(HttpStatus.CONFLICT);
        }
    }

    @Test
    void anArticleDeletedInTheSameMomentGivesTheTextBack() {
        theSavingFailsWith(new ArticleNotFoundException(ID));
        givesTheTextBack(save());
    }

    @Test
    void anArticleDeletedAfterAConflictOrARefusalGivesTheTextBack() {
        Optional<EditorArticleView> found = query.article(null, ID).or(() ->
                Optional.of(new EditorArticleView(ARTICLE, null, "https://dcis.example.org/")));
        for (RuntimeException failure : List.of(new ConcurrentArticleChangeException(ID),
                new ArticleRuleException(ArticleRuleException.STATE))) {
            when(query.article(any(EditorCaller.class), eq(ID))).thenReturn(found, Optional.empty());
            theSavingFailsWith(failure);

            givesTheTextBack(save());
        }
    }

    @Test
    void anArticleDeletedBeforeThePreviewGivesTheTextBack() {
        when(query.preview(any(), any(), any(), any())).thenReturn(Optional.empty());

        givesTheTextBack(controller.preview(ID, EDITOR, request, Locale.UK));
    }

    @Test
    void aDroppedImageOfAConcurrentChangeIsRefusedAsText() {
        when(images.store(any(), any())).thenReturn(new UUID(0, 3));
        when(command.attachImage(any(), any(), anyInt(), any())).thenThrow(new OptimisticLockingFailureException("SYN"));

        Object answer = controller.inlineImage(ID, EDITOR, request, Locale.UK);

        assertThat(answer).isInstanceOf(ResponseEntity.class);
        assertThat(((ResponseEntity<?>) answer).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }
}
