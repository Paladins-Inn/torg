/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.cen.application.port.in.ArticleDeletionCommand;
import de.paladinsinn.torg.cen.application.port.in.ArticleEditorQuery;
import de.paladinsinn.torg.cen.domain.FactionCatalogue;
import de.paladinsinn.torg.cen.security.EditorCallerFactory;
import de.paladinsinn.torg.cen.web.CenFrames;
import org.junit.jupiter.api.Test;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.TestingAuthenticationToken;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Another transaction wins against a deletion, for example with a lock (ADR-065): nothing is deleted. */
class EditorDeletionControllerTest {
    @Test
    void aLostRaceDeletesNoImageAndLeadsBack() {
        ArticleEditorQuery articles = mock(ArticleEditorQuery.class);
        ArticleDeletionCommand deletion = mock(ArticleDeletionCommand.class);
        EditorImages images = mock(EditorImages.class);
        when(deletion.delete(any(), any())).thenThrow(new CannotAcquireLockException("SYN"));
        EditorDeletionController controller = new EditorDeletionController(articles, deletion,
                new EditorCallerFactory(new FactionCatalogue(List.of("delphi-council"))), images,
                mock(EditorViews.class), mock(CenFrames.class));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setParameter("article", new UUID(0, 1) + ":DRAFT:");

        assertThat(controller.delete(new TestingAuthenticationToken("syn", "", "ROLE_EDITOR"), request).getViewName())
                .isEqualTo("redirect:/editor?page=1");
        verifyNoInteractions(images);
    }
}
