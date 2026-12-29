/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointCommand;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointEvaluationQuery;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointFilter;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointQuery;
import de.paladinsinn.torg.dcis.application.port.in.FactionXpQuery;
import de.paladinsinn.torg.dcis.application.port.in.InvalidDecisionPointException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OutcomeFilter;
import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointEvaluation;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointShown;
import de.paladinsinn.torg.dcis.application.port.in.LongTextChangedException;
import de.paladinsinn.torg.dcis.domain.model.DecisionPointState;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.DecisionPointImages;
import de.paladinsinn.torg.dcis.support.Factions;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.DecisionPointFormInput;
import de.paladinsinn.torg.dcis.web.model.FormErrors;
import de.paladinsinn.torg.dcis.web.model.Frame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.ui.ConcurrentModel;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.UnaryOperator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The branches of the pages of the decision points that need no database (ADR-062): the HTMX lists of the tabs, the
 * tabs of the detail page for the roles, the filters, blank and malformed XP of a rating, and the fields of the form
 * with image, window, and violations of the use case.
 */
class DecisionPointPagesControllerTest {
    private static final String TEXT = "SYN long text";
    private static final UUID ID = UUID.fromString("00000000-0000-4000-8000-00000000d0b1");
    private static final UUID IMAGE = UUID.fromString("00000000-0000-4000-8000-00000000d0b2");
    private static final OperativeCaller ORGA = new OperativeCaller("test-orga", Set.of("ORGA"),
            UUID.fromString("00000000-0000-4000-8000-00000000d0b3"));
    private static final OperativeCaller ANONYMOUS = OperativeCaller.anonymous();

    private final DecisionPointQuery query = mock(DecisionPointQuery.class);
    private final DecisionPointCommand command = mock(DecisionPointCommand.class);
    private final DecisionPointEvaluationQuery evaluation = mock(DecisionPointEvaluationQuery.class);
    private final OperativeCallerFactory callers = mock(OperativeCallerFactory.class);
    private final FactionSelection selection = mock(FactionSelection.class);
    private final DcisViewMapper views = mock(DcisViewMapper.class);
    private final DecisionPointViewMapper mapper = mock(DecisionPointViewMapper.class);
    private final ImageFields imageFields = mock(ImageFields.class);
    private final DecisionPointImages images = mock(DecisionPointImages.class);
    private final Factions factions = mock(Factions.class);
    private final Authentication auth = mock(Authentication.class);
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final ConcurrentModel model = new ConcurrentModel();
    private final MessageLocalizer t = TestLocalizer.create();
    private final DecisionPoint point = DecisionPoint.builder().id(ID).version(1).name("SYN point").longText(TEXT)
            .factions(Set.of("alpha", "beta")).build();
    private DecisionPointPagesController controller;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-24T10:00:00Z"), ZoneOffset.UTC);
        FormDates dates = new FormDates(new de.paladinsinn.torg.core.i18n.time.UserTime(r -> ZoneId.of("UTC"),
                new TorgI18nProperties(), clock).withZone(ZoneId.of("UTC"), java.util.Locale.UK));
        controller = new DecisionPointPagesController(query, command, evaluation, mock(FactionXpQuery.class), callers,
                selection, views, mapper, dates, imageFields, images, factions, t);
        when(callers.from(auth)).thenReturn(ORGA);
        when(views.frame(any(), any(), any())).thenReturn(new Frame(t, "", "f", null, List.of(), List.of(), true,
                true, "test-orga", null, "/history", List.of()));
        when(query.findById(eq(ID), anyBoolean(), any())).thenReturn(Optional.of(point));
        when(query.state(any())).thenReturn(DecisionPointState.OPEN);
        when(evaluation.missions(any(), any(), any())).thenReturn(none());
        when(evaluation.reports(any(), any(), any())).thenReturn(none());
        when(evaluation.notes(any(), any(), any())).thenReturn(none());
        when(evaluation.outcomes(any(), any(), any(), any())).thenReturn(none());
        when(evaluation.operatives(any(), any(), any(), any())).thenReturn(none());
        when(evaluation.evaluation(any(), any())).thenReturn(DecisionPointEvaluation.empty());
        when(factions.labels(any())).thenReturn(UnaryOperator.identity());
        when(factions.isKnown(any())).thenAnswer(invocation -> "alpha".equals(invocation.getArgument(0))
                || "beta".equals(invocation.getArgument(0)));
        when(imageFields.resolve(any(), any(), anyBoolean(), any(), any()))
                .thenReturn(new ImageFields.Image(null, null));
    }

    private static <T> Page<T> none() {
        return new Page<>(List.of(), 0, 10, 0);
    }

    // ---- list and detail ----

    @Test
    void aKnownFactionFiltersTheListAndAnUnknownStateFiltersNothing() {
        when(query.search(any(), any(), any())).thenReturn(none());
        ArgumentCaptor<DecisionPointFilter> filter = ArgumentCaptor.forClass(DecisionPointFilter.class);

        controller.list(" SYN ", "alpha", "bogus", false, 1, auth, request, model);
        controller.list(null, "unknown", "due", false, 1, auth, request, model);

        verify(query, org.mockito.Mockito.times(2)).search(filter.capture(), any(), any());
        assertThat(filter.getAllValues()).extracting(DecisionPointFilter::faction).containsExactly("alpha", null);
        assertThat(filter.getAllValues()).extracting(DecisionPointFilter::state)
                .containsExactly(null, DecisionPointState.DUE);
    }

    @Test
    void theFiltersOfTheTabsIgnoreUnknownValues() {
        assertThat(DecisionPointPagesController.filter("bogus", "bogus", "no-id")).isEqualTo(OutcomeFilter.all());
        assertThat(DecisionPointPagesController.filter(" ", null, ID.toString()).target()).isEqualTo(ID);
    }

    @Test
    void everyTabOfTheDetailPageIsOpenForAManager() {
        for (String tab : List.of("details", "missions", "reports", "notes", "rows", "operatives")) {
            assertThat(controller.detail(ID, tab, 2, null, null, null, auth, request, new ConcurrentModel()))
                    .isEqualTo("dcis/pages/decisionPointDetail");
        }
    }

    @Test
    void aReaderWithoutTheRightSeesOnlyTheDetailsInsteadOfASecretTab() {
        when(callers.from(auth)).thenReturn(ANONYMOUS);

        for (String tab : List.of("rows", "missions")) {
            assertThat(controller.detail(ID, tab, 1, null, null, null, auth, request, new ConcurrentModel()))
                    .isEqualTo("dcis/pages/decisionPointDetail");
        }
    }

    @Test
    void anHtmxRequestGetsOnlyTheListOfTheTab() {
        for (String tab : List.of("missions", "reports", "notes")) {
            assertThat(controller.tab(ID, tab, 1, null, null, null, "true", auth, request, response, model))
                    .isEqualTo("dcis/fragments/decisionPointLinks");
        }
        for (String tab : List.of("rows", "operatives")) {
            assertThat(controller.tab(ID, tab, 1, null, null, null, "true", auth, request, response, model))
                    .isEqualTo("dcis/fragments/decisionPointOutcomes");
        }
        assertThat(controller.tab(ID, "rows", 1, null, null, null, null, auth, request, response, model))
                .isEqualTo("dcis/pages/decisionPointDetail");
    }

    @Test
    void aMissingDecisionPointCannotBeChangedOrRated() {
        when(query.findById(ID, false, ORGA)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.editForm(ID, auth, request, model))
                .isInstanceOf(DecisionPointNotFoundException.class);
    }

    // ---- rating ----

    @Test
    void blankXpIsSkippedAndMalformedXpIsAnErrorOfTheField() {
        when(query.findById(ID, false, ORGA)).thenReturn(Optional.of(point));
        Map<String, String> parameters = new LinkedHashMap<>();
        parameters.put("xp.alpha", "  ");
        parameters.put("xp.beta", "many");
        parameters.put("expectedXp.alpha", "3");
        parameters.put("expectedXp.beta", "x");

        String view = controller.rate(ID, null, TEXT, parameters, auth, request, response, model);

        assertThat(view).isEqualTo("dcis/pages/decisionPointRating");
        assertThat(response.getStatus()).isEqualTo(422);
        verify(command, never()).rate(any(), anyMap(), any(), any(), any(), any());
        // The refused form keeps the rating that it showed at first; a malformed value matches no rating.
        verify(mapper).rating(any(), any(), any(), any(), eq(Map.of("alpha", 3, "beta", -1)), any(), any());
    }

    @Test
    void theViolationsOfARatingNameTheFactionOfTheXp() {
        when(query.findById(ID, false, ORGA)).thenReturn(Optional.of(point));
        doThrow(new InvalidDecisionPointException(List.of(Violation.of("xp.alpha", Violation.RANGE, 0, "beta"),
                Violation.of("xp.beta", Violation.RANGE, 0, "other"),
                Violation.of("historyEntry", Violation.LENGTH, 1, 5))))
                .when(command).rate(any(), anyMap(), any(), any(), any(), any());

        String view = controller.rate(ID, "entry", TEXT, Map.of("xp.alpha", "5", "xp.beta", "7"), auth, request,
                response, model);

        assertThat(view).isEqualTo("dcis/pages/decisionPointRating");
        assertThat(response.getStatus()).isEqualTo(422);
    }

    /** The refused page shows the present text and keeps the input (ADR-062). */
    @Test
    void aRatingOfAnUnreadTextShowsThePresentTextAndKeepsTheInput() {
        DecisionPoint present = point.toBuilder().longText("SYN new text").build();
        when(query.findById(ID, false, ORGA)).thenReturn(Optional.of(point), Optional.of(present));
        doThrow(new LongTextChangedException(ID)).when(command).rate(any(), anyMap(), any(), any(), any(), any());
        Map<String, String> parameters = Map.of("xp.alpha", "5", "xp.beta", "7");

        String view = controller.rate(ID, "entry", TEXT, parameters, auth, request, response, model);

        assertThat(view).isEqualTo("dcis/pages/decisionPointRating");
        assertThat(response.getStatus()).isEqualTo(409);
        verify(mapper).rating(any(), eq(present), any(), eq(Map.of("alpha", "5", "beta", "7")), eq(Map.of()),
                eq("entry"), any());
        assertThat(((FormErrors) model.getAttribute(FormErrors.ATTRIBUTE)).links()).containsValue("dcis-rating-story");
    }

    /** The page after an invalid input shows the present text too, so it says if the user did not read it. */
    @Test
    void anInvalidRatingAlsoNamesAChangedText() {
        when(query.findById(ID, false, ORGA)).thenReturn(Optional.of(point));

        controller.rate(ID, null, "SYN old text", Map.of("xp.alpha", "many"), auth, request, response, model);

        assertThat(response.getStatus()).isEqualTo(422);
        assertThat(((FormErrors) model.getAttribute(FormErrors.ATTRIBUTE)).links()).hasSize(2)
                .containsValue("dcis-rating-story");
        verify(command, never()).rate(any(), anyMap(), any(), any(), any(), any());
    }

    // ---- form ----

    private DecisionPointFormInput input(final Boolean removeImage, final String image, final String start,
                                         final String target, final List<String> factionSlugs) {
        return new DecisionPointFormInput(null, null, "SYN new", null, null, image, null, removeImage, start, target,
                factionSlugs, "entry", null);
    }

    @Test
    void aFormWithoutFactionsAndWithARemovedImageCreatesTheDecisionPoint() {
        when(command.create(any(), any(), any())).thenReturn(point);
        when(imageFields.resolve(any(), any(), anyBoolean(), any(), any()))
                .thenReturn(new ImageFields.Image(null, null));

        String view = controller.create(input(true, null, "2027-01-01", "2027-01-31", null), auth, request, response,
                model);

        assertThat(view).isEqualTo("redirect:/history/" + ID);
        ArgumentCaptor<DecisionPoint> saved = ArgumentCaptor.forClass(DecisionPoint.class);
        verify(command).create(saved.capture(), eq("entry"), eq(ORGA));
        assertThat(saved.getValue().getImage()).isNull();
        assertThat(saved.getValue().getFactions()).isEmpty();
    }

    @Test
    void anUploadedOrChosenImageIsAttached() {
        when(query.findById(ID, false, ORGA)).thenReturn(Optional.of(point));
        when(command.update(any(), any(), any(), any(), any())).thenReturn(point);
        when(imageFields.resolve(any(), any(), anyBoolean(), any(), any()))
                .thenReturn(new ImageFields.Image(null, IMAGE));
        controller.edit(ID, input(null, null, null, null, List.of("alpha")), auth, request, response, model);
        when(imageFields.resolve(any(), any(), anyBoolean(), any(), any()))
                .thenReturn(new ImageFields.Image(null, null));
        when(images.choose(eq("/images/" + IMAGE), any())).thenReturn(Optional.of(IMAGE));
        controller.edit(ID, input(false, "/images/" + IMAGE, null, null, List.of("alpha")), auth, request, response,
                model);

        ArgumentCaptor<DecisionPoint> changes = ArgumentCaptor.forClass(DecisionPoint.class);
        verify(command, org.mockito.Mockito.times(2)).update(eq(ID), changes.capture(), any(), any(), eq(ORGA));
        assertThat(changes.getAllValues()).extracting(DecisionPoint::getImage).containsExactly(IMAGE, IMAGE);
        controller.edit(ID, new DecisionPointFormInput(true, List.of("beta"), "SYN new", null, null, null, null, true,
                null, null, List.of("alpha"), "entry", null), auth, request, response, model);
        verify(command).update(eq(ID), any(), eq(new DecisionPointShown(true, Set.of("beta"))), any(), eq(ORGA));
    }

    @Test
    void theFramingIsStoredForAnUploadAndForTheUnchangedImageOnly() {
        UUID other = UUID.fromString("00000000-0000-4000-8000-00000000d0b4");
        DecisionPoint framed = point.toBuilder().image(IMAGE).build();
        List<String> factionSlugs = List.of("alpha");
        when(images.choose(eq("/images/" + IMAGE), any())).thenReturn(Optional.of(IMAGE));
        when(images.choose(eq("/images/" + other), any())).thenReturn(Optional.of(other));
        when(command.update(any(), any(), any(), any(), any())).thenAnswer(call -> call.getArgument(1));
        when(command.create(any(), any(), any())).thenAnswer(call -> call.getArgument(0));

        // A stored image chosen for a decision point without image, and one that replaces another image.
        controller.edit(ID, input(null, "/images/" + IMAGE, null, null, factionSlugs), auth, request, response, model);
        when(query.findById(ID, false, ORGA)).thenReturn(Optional.of(framed));
        controller.edit(ID, input(null, "/images/" + other, null, null, factionSlugs), auth, request, response, model);
        controller.create(input(null, "/images/" + IMAGE, null, null, factionSlugs), auth, request, response, model);
        verify(imageFields, never()).frame(any(), any(), anyBoolean(), any());

        controller.edit(ID, input(null, "/images/" + IMAGE, null, null, factionSlugs), auth, request, response, model);
        verify(imageFields).frame("image", IMAGE, false, ORGA);

        when(imageFields.resolve(any(), any(), anyBoolean(), any(), any()))
                .thenReturn(new ImageFields.Image(null, other));
        controller.edit(ID, input(null, null, null, null, factionSlugs), auth, request, response, model);
        verify(imageFields).frame("image", other, true, ORGA);
    }

    @Test
    void aDateThatIsNoDateAndTheViolationsOfTheUseCaseShowTheFormAgain() {
        when(query.newDecisionPoint(null)).thenReturn(point);
        doThrow(new InvalidDecisionPointException(List.of(Violation.of("name", Violation.REQUIRED))))
                .when(command).create(any(), any(), any());

        String created = controller.create(input(false, null, "soon", "later", List.of("alpha")), auth, request,
                response, model);
        when(query.findById(ID, false, ORGA)).thenReturn(Optional.of(point));
        doThrow(new InvalidDecisionPointException(List.of(Violation.of("name", Violation.REQUIRED))))
                .when(command).update(any(), any(), any(), any(), any());
        String changed = controller.edit(ID, input(false, null, "2027-01-01", null, List.of("alpha")), auth, request,
                new MockHttpServletResponse(), new ConcurrentModel());

        assertThat(created).isEqualTo("dcis/pages/decisionPointForm");
        assertThat(changed).isEqualTo("dcis/pages/decisionPointForm");
        assertThat(response.getStatus()).isEqualTo(422);
        verify(imageFields, org.mockito.Mockito.times(2)).discard(any(), eq(ORGA));
    }
}
