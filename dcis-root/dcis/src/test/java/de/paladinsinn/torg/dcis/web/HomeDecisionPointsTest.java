/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.application.article.ArticleQuery;
import de.paladinsinn.torg.core.content.article.ArticleRenderer;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.BulletinBoardQuery;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;
import de.paladinsinn.torg.dcis.domain.model.DecisionPointState;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.web.model.Brand;
import de.paladinsinn.torg.dcis.web.model.DecisionPointTileView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.HomeBriefingsView;
import de.paladinsinn.torg.dcis.web.model.HomeView;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.ui.ConcurrentModel;

import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The home page shows the rated decision points of the faction of the session as tiles below the article (ADR-062).
 */
class HomeDecisionPointsTest {
    private final DecisionPointQuery query = mock(DecisionPointQuery.class);
    private final DecisionPointViewMapper mapper = mock(DecisionPointViewMapper.class);
    private final Frame frame = new Frame(null, "", "f", new Brand("DCIS", null), List.of(), List.of(), false, false,
            null, null, "/", List.of());
    private final DecisionPoint point = DecisionPoint.builder().id(UUID.randomUUID()).name("SYN").build();
    private final DecisionPointTileView tile = new DecisionPointTileView("/history/x", "SYN", null, null,
            "date", "Delphi Council", "rated", "Rated", false, null);

    @Test
    @SuppressWarnings("unchecked")
    void theTilesAreTheRatedDecisionPointsOfTheFaction() {
        when(query.ratedOfFaction("f", new PageRequest(0, HomeDecisionPoints.LIMIT)))
                .thenReturn(new Page<>(List.of(point), 0, HomeDecisionPoints.LIMIT, 1));
        when(query.state(point)).thenReturn(DecisionPointState.RATED);
        when(mapper.tiles(eq(frame), eq(List.of(point)), any(Function.class))).thenAnswer(invocation -> {
            Function<DecisionPoint, DecisionPointState> state = invocation.getArgument(2);
            assertThat(state.apply(point)).isEqualTo(DecisionPointState.RATED);
            return List.of(tile);
        });

        assertThat(new HomeDecisionPoints(query, mapper).tiles(frame, "f")).containsExactly(tile);
    }

    @Test
    void theHomePageShowsTheTilesBelowTheArticle() {
        HomeDecisionPoints tiles = mock(HomeDecisionPoints.class);
        BulletinBoardQuery board = mock(BulletinBoardQuery.class);
        OperativeCallerFactory callers = mock(OperativeCallerFactory.class);
        FactionSelection selection = mock(FactionSelection.class);
        DcisViewMapper views = mock(DcisViewMapper.class);
        HomeViewMapper homes = mock(HomeViewMapper.class);
        ArticleQuery articles = mock(ArticleQuery.class);
        Authentication auth = mock(Authentication.class);
        MockHttpServletRequest request = new MockHttpServletRequest();
        when(callers.from(auth)).thenReturn(OperativeCaller.anonymous());
        when(selection.current(request)).thenReturn("f");
        when(views.frame(any(), any(), any())).thenReturn(frame);
        when(articles.viewBySlug("home", Locale.UK)).thenReturn(Optional.empty());
        when(board.openBriefings(any(), any(), any(), any())).thenReturn(new Page<>(List.of(), 0, 12, 0));
        when(homes.briefingList(any(), any())).thenReturn(mock(HomeBriefingsView.class));
        when(tiles.tiles(frame, "f")).thenReturn(List.of(tile));
        HomePagesController controller = new HomePagesController(articles, new ArticleRenderer(), board, callers,
                selection, views, homes, new CalendarMonths(mock(FormDates.class), Clock.systemUTC()), tiles);
        ConcurrentModel model = new ConcurrentModel();

        controller.home(null, null, 1, Locale.UK, auth, request, new MockHttpServletResponse(), model);

        assertThat(((HomeView) model.getAttribute("view")).decisionPoints()).containsExactly(tile);
        assertThat(new HomeView(frame, null, null, List.of(), null, null).decisionPoints()).isEmpty();
    }
}
