/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.codex.application.port.in.NotificationSeverity;
import de.paladinsinn.torg.codex.systeminformation.CodexSystemInformationCallers;
import de.paladinsinn.torg.codex.web.notification.CsrfViewModel;
import de.paladinsinn.torg.codex.web.notification.WebNotificationSupport;
import de.paladinsinn.torg.core.application.systeminformation.InvalidSystemInformationException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationAccessDeniedException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCaller;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCommand;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationConflictException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationDraft;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationNotFoundException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationPage;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationQuery;
import de.paladinsinn.torg.core.content.article.ArticleRenderer;
import de.paladinsinn.torg.core.content.systeminformation.web.DateOnlySystemInformationFormTimes;
import de.paladinsinn.torg.core.content.systeminformation.web.SystemInformationForm;
import de.paladinsinn.torg.core.content.systeminformation.web.SystemInformationViews;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformation;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformationPolicy;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformationStatus;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformationViolation;
import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The admin pages of the system information in the Torg Codex (ADR-059) with the use cases mocked: the wiring of the
 * shared views, the admin check, the redirects with the toast of the confirmation, and the error pages. The rules of
 * the system information are tested in {@code torg-content}.
 */
class SystemInformationAdminControllerTest {
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-24T12:00:00Z");
    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
    private static final SystemInformationCaller ADMIN = new SystemInformationCaller("chief", true);
    private static final SystemInformationCaller READER = new SystemInformationCaller("editor", false);
    private static final CsrfViewModel CSRF = new CsrfViewModel("_csrf", "X-CSRF-TOKEN", "token");

    private SystemInformationQuery query;
    private SystemInformationCommand command;
    private CodexSystemInformationCallers callers;
    private EditorialChrome chromes;
    private WebNotificationSupport notifications;
    private SystemInformationAdminController controller;
    private ExtendedModelMap model;
    private MockHttpServletRequest request;
    private MockHttpServletResponse response;
    private CsrfViewModel csrf;

    @BeforeEach
    void setUp() {
        query = mock(SystemInformationQuery.class);
        command = mock(SystemInformationCommand.class);
        callers = mock(CodexSystemInformationCallers.class);
        chromes = mock(EditorialChrome.class);
        notifications = mock(WebNotificationSupport.class);
        csrf = CSRF;
        when(callers.current()).thenReturn(ADMIN);
        when(chromes.of(anyString(), any(HttpServletRequest.class))).thenAnswer(invocation ->
                new EditorialViews.Chrome(invocation.getArgument(0), csrf, null, null));
        var clock = Clock.fixed(Instant.from(NOW), ZoneOffset.UTC);
        var views = new SystemInformationViews(new ArticleRenderer(),
                new SystemInformationPolicy(List.of("en", "de"), "en", 100),
                new DateOnlySystemInformationFormTimes(), clock);
        var userTime = new UserTime(servletRequest -> ZoneId.of("Europe/Berlin"), new TorgI18nProperties(), clock);
        controller = new SystemInformationAdminController(query, command, views, callers, chromes, notifications,
                userTime);
        model = new ExtendedModelMap();
        request = new MockHttpServletRequest();
        response = new MockHttpServletResponse();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    private static SystemInformation message(final SystemInformationStatus status) {
        return SystemInformation.builder().id(ID).texts(Map.of("en", "**Maintenance**", "de", "Wartung"))
                .start(OffsetDateTime.parse("2026-12-23T23:00:00Z")).status(status).created(NOW.minusDays(1))
                .modified(NOW.minusHours(1)).archived(status == SystemInformationStatus.ARCHIVED ? NOW : null)
                .version(3L).build();
    }

    private static SystemInformationForm form(final String start, final String end) {
        var form = new SystemInformationForm();
        form.setTexts(new java.util.LinkedHashMap<>(Map.of("en", "Text")));
        form.setStartDate(start == null ? null : LocalDate.parse(start));
        form.setEndDate(end == null ? null : LocalDate.parse(end));
        form.setVersion(3L);
        return form;
    }

    private static BindingResult noErrors() {
        return new BeanPropertyBindingResult(new SystemInformationForm(), "form");
    }

    private static BindingResult errors(final String... fields) {
        var binding = noErrors();
        for (String field : fields) {
            binding.addError(new FieldError("form", field, "x", true, null, null, "bad"));
        }
        return binding;
    }

    @SuppressWarnings("unchecked")
    private <T> T page() {
        return (T) model.getAttribute("page");
    }

    @Test
    void theOverviewShowsTheCurrentMessageWithADeleteButton() {
        when(query.findCurrent()).thenReturn(java.util.Optional.of(message(SystemInformationStatus.CURRENT)));

        assertThat(controller.overview(model, request)).isEqualTo("admin/pages/systemInformation");

        SystemInformationPages.Overview page = page();
        assertThat(page.chrome().title()).isEqualTo("System information");
        assertThat(page.current().deleteAction()).isEqualTo("/admin/system-information/current/delete");
        assertThat(page.current().editUrl()).isEqualTo("/admin/system-information/" + ID + "/edit");
        assertThat(page.current().backUrl()).isEqualTo("/admin");
        assertThat(page.current().csrfParameter()).isEqualTo("_csrf");
        assertThat(page.current().csrfToken()).isEqualTo("token");
        assertThat(page.current().start()).contains("Dec 24, 2026").contains("12:00");
    }

    @Test
    void theOverviewWithoutACurrentMessageHasNoDetailAndNoCsrfWithoutProtection() {
        csrf = null;
        when(query.findCurrent()).thenReturn(java.util.Optional.empty());

        assertThat(controller.overview(model, request)).isEqualTo("admin/pages/systemInformation");

        SystemInformationPages.Overview page = page();
        assertThat(page.current()).isNull();
        assertThat(page.text().apply("system-information.empty.current")).isNotEqualTo("system-information.empty.current");
    }

    @Test
    void thePageShowsNoToastOfItsOwnBecauseTheEventOfTheChangeAsksForIt() {
        when(query.findCurrent()).thenReturn(java.util.Optional.empty());

        controller.overview(model, request);

        org.mockito.Mockito.verifyNoInteractions(notifications);
    }

    @Test
    void aCallerWithoutTheAdminAuthorityIsDenied() {
        when(callers.current()).thenReturn(READER);

        assertThatThrownBy(() -> controller.overview(model, request))
                .isInstanceOf(SystemInformationAccessDeniedException.class);
        assertThatThrownBy(() -> controller.history(1, model, request))
                .isInstanceOf(SystemInformationAccessDeniedException.class);
        assertThatThrownBy(() -> controller.newForm(model, request))
                .isInstanceOf(SystemInformationAccessDeniedException.class);
        assertThatThrownBy(() -> controller.delete(request))
                .isInstanceOf(SystemInformationAccessDeniedException.class);

        assertThat(controller.denied(model, request, response)).isEqualTo("admin/pages/catalogDenied");
        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(model.getAttribute("page")).isEqualTo(new EditorialViews.Chrome("Not allowed", CSRF, null, null));
    }

    @Test
    void theHistoryListsTheOldMessagesWithTheirLinks() {
        when(query.findHistory(0, 25, ADMIN)).thenReturn(
                new SystemInformationPage(List.of(message(SystemInformationStatus.ARCHIVED)), 0, 25, 1));

        assertThat(controller.history(0, model, request)).isEqualTo("admin/pages/systemInformationHistory");

        SystemInformationPages.History page = page();
        assertThat(page.rows()).singleElement().satisfies(row -> {
            assertThat(row.detailUrl()).isEqualTo("/admin/system-information/" + ID);
            assertThat(row.editUrl()).isEqualTo("/admin/system-information/" + ID + "/edit");
            assertThat(row.archived()).contains("Dec 24, 2026");
        });
        assertThat(page.pager().pages()).isEqualTo(1);
        assertThat(page.pager().links()).containsOnlyKeys(1);
        assertThat(page.pager().firstUrl()).isNull();
        assertThat(page.pager().nextUrl()).isNull();
        assertThat(page.pager().summary()).isEqualTo("Showing 1–1 of 1");
    }

    @Test
    void theHistoryOffersTheSizesAndKeepsAChosenSizeInThePageLinks() {
        request.setParameter("size", "10");
        when(query.findHistory(0, 10, ADMIN)).thenReturn(new SystemInformationPage(List.of(), 0, 10, 31));

        controller.history(1, model, request);

        SystemInformationPages.Pager pager = this.<SystemInformationPages.History>page().pager();
        assertThat(pager.selectable()).isTrue();
        assertThat(pager.selectedSize()).isEqualTo("10");
        assertThat(pager.sizeOptions()).containsKeys("10", "25", "50", "75", "100", "150", "all");
        assertThat(pager.nextUrl()).isEqualTo("/admin/system-information/history?page=2&size=10");
        assertThat(pager.sizeNote()).isNull();
    }

    @Test
    void aShortHistoryOffersNoSizeSelector() {
        when(query.findHistory(0, 25, ADMIN)).thenReturn(new SystemInformationPage(List.of(), 0, 25, 10));

        controller.history(1, model, request);

        assertThat(this.<SystemInformationPages.History>page().pager().selectable()).isFalse();
        assertThat(this.<SystemInformationPages.History>page().pager().selectedSize()).isEqualTo("25");
    }

    @Test
    void allIsCutAtTheLargestPageAndThePagerSaysSo() {
        request.setParameter("size", "all");
        when(query.findHistory(0, 500, ADMIN)).thenReturn(new SystemInformationPage(List.of(), 0, 500, 650));

        controller.history(1, model, request);

        assertThat(this.<SystemInformationPages.History>page().pager().sizeNote())
                .isEqualTo("All shows at most 500 messages on a page. Use the page links for the rest.");
        assertThat(this.<SystemInformationPages.History>page().pager().selectedSize()).isEqualTo("all");
    }

    @Test
    void allWithoutACutHasNoNote() {
        request.setParameter("size", "all");
        when(query.findHistory(0, 500, ADMIN)).thenReturn(new SystemInformationPage(List.of(), 0, 500, 40));

        controller.history(1, model, request);

        assertThat(this.<SystemInformationPages.History>page().pager().sizeNote()).isNull();
    }

    @Test
    void theHistoryOfAMiddlePageLinksThePagesAround() {
        when(query.findHistory(4, 25, ADMIN)).thenReturn(new SystemInformationPage(List.of(), 4, 25, 190));

        controller.history(5, model, request);

        SystemInformationPages.History page = page();
        assertThat(page.pager().page()).isEqualTo(5);
        assertThat(page.pager().pages()).isEqualTo(8);
        assertThat(page.pager().links()).containsOnlyKeys(3, 4, 5, 6, 7);
        assertThat(page.pager().firstUrl()).isEqualTo("/admin/system-information/history?page=1");
        assertThat(page.pager().previousUrl()).isEqualTo("/admin/system-information/history?page=4");
        assertThat(page.pager().nextUrl()).isEqualTo("/admin/system-information/history?page=6");
        assertThat(page.pager().lastUrl()).isEqualTo("/admin/system-information/history?page=8");
        assertThat(page.pager().summary()).isEqualTo("Showing 101–125 of 190");
    }

    @Test
    void anEmptyHistoryHasNoSummaryAndTheLastPageNoNextLink() {
        when(query.findHistory(anyInt(), eq(25), eq(ADMIN))).thenReturn(new SystemInformationPage(List.of(), 0, 25, 0));

        controller.history(-3, model, request);

        SystemInformationPages.History page = page();
        assertThat(page.pager().summary()).isEmpty();
        verify(query).findHistory(0, 25, ADMIN);

        when(query.findHistory(1, 25, ADMIN)).thenReturn(new SystemInformationPage(List.of(), 1, 25, 50));
        controller.history(2, model, request);
        SystemInformationPages.History last = page();
        assertThat(last.pager().nextUrl()).isNull();
        assertThat(last.pager().lastUrl()).isNull();
        assertThat(last.pager().previousUrl()).isEqualTo("/admin/system-information/history?page=1");
    }

    @Test
    void theDetailOfTheCurrentMessageLeadsBackToTheOverviewAndOfAnOldOneToTheHistory() {
        when(query.findById(ID, ADMIN)).thenReturn(java.util.Optional.of(message(SystemInformationStatus.CURRENT)));
        assertThat(controller.detail(ID, model, request)).isEqualTo("admin/pages/systemInformationDetail");
        SystemInformationPages.Detail current = page();
        assertThat(current.view().backUrl()).isEqualTo("/admin/system-information");
        assertThat(current.view().deleteAction()).isNotNull();

        when(query.findById(ID, ADMIN)).thenReturn(java.util.Optional.of(message(SystemInformationStatus.ARCHIVED)));
        controller.detail(ID, model, request);
        SystemInformationPages.Detail old = page();
        assertThat(old.view().backUrl()).isEqualTo("/admin/system-information/history");
        assertThat(old.view().deleteAction()).isNull();
    }

    @Test
    void anUnknownMessageEndsInTheNotFoundPage() {
        when(query.findById(ID, ADMIN)).thenReturn(java.util.Optional.empty());

        assertThatThrownBy(() -> controller.detail(ID, model, request))
                .isInstanceOf(SystemInformationNotFoundException.class);
        assertThatThrownBy(() -> controller.editForm(ID, model, request))
                .isInstanceOf(SystemInformationNotFoundException.class);
        assertThatThrownBy(() -> controller.edit(ID, form(null, null), noErrors(), model, request, response))
                .isInstanceOf(SystemInformationNotFoundException.class);

        assertThat(controller.notFound(model, request, response)).isEqualTo("admin/pages/catalogNotFound");
        assertThat(response.getStatus()).isEqualTo(404);
    }

    @Test
    void theFormOfANewMessageHasOneFieldPerLanguageAndPostsToTheCollection() {
        assertThat(controller.newForm(model, request)).isEqualTo("admin/pages/systemInformationForm");

        SystemInformationPages.Form page = page();
        assertThat(page.heading()).isEqualTo("New system information");
        assertThat(page.form().action()).isEqualTo("/admin/system-information");
        assertThat(page.form().cancelUrl()).isEqualTo("/admin/system-information");
        assertThat(page.form().texts()).extracting("language").containsExactly("en", "de");
        assertThat(page.form().version()).isNull();
        assertThat(page.form().csrfParameter()).isEqualTo("_csrf");
    }

    @Test
    void theFormOfAChangedMessageShowsTheDatesInTheZoneOfTheBrowser() {
        csrf = null;
        when(query.findById(ID, ADMIN)).thenReturn(java.util.Optional.of(message(SystemInformationStatus.CURRENT)));

        assertThat(controller.editForm(ID, model, request)).isEqualTo("admin/pages/systemInformationForm");

        SystemInformationPages.Form page = page();
        assertThat(page.heading()).isEqualTo("Edit system information");
        assertThat(page.form().action()).isEqualTo("/admin/system-information/" + ID);
        // 2026-12-23T23:00:00Z is 2026-12-24 00:00 in Berlin.
        assertThat(page.form().startDate()).isEqualTo("2026-12-24");
        assertThat(page.form().version()).isEqualTo(3L);
        assertThat(page.form().csrfToken()).isNull();
    }

    @Test
    void aNewMessageIsPublishedWithTheDatesOfTheZoneOfTheBrowserAndConfirmedAfterTheRedirect() {
        var published = ArgumentCaptor.forClass(SystemInformationDraft.class);
        when(command.publish(published.capture(), eq(ADMIN))).thenReturn(message(SystemInformationStatus.CURRENT));

        var target = controller.publish(form("2026-12-25", "2026-12-26"), noErrors(), model, request, response);

        assertThat(target).isEqualTo("redirect:/admin/system-information");
        assertThat(published.getValue().start()).isEqualTo(OffsetDateTime.parse("2026-12-24T23:00:00Z"));
        assertThat(published.getValue().end()).isEqualTo(OffsetDateTime.parse("2026-12-26T22:59:59Z"));
    }

    @Test
    void aRejectedNewMessageShowsTheViolationsAtTheirFields() {
        when(command.publish(any(), eq(ADMIN))).thenThrow(new InvalidSystemInformationException(List.of(
                new SystemInformationViolation("texts.en", SystemInformationViolation.REQUIRED, "required"))));

        var target = controller.publish(form(null, null), noErrors(), model, request, response);

        assertThat(target).isEqualTo("admin/pages/systemInformationForm");
        assertThat(response.getStatus()).isEqualTo(422);
        SystemInformationPages.Form page = page();
        assertThat(page.form().texts().getFirst().error()).isEqualTo("This value is required.");
    }

    @Test
    void anInvalidDateIsRejectedWithoutCallingTheUseCase() {
        var target = controller.publish(form(null, null), errors("startDate", "endDate"), model, request, response);

        assertThat(target).isEqualTo("admin/pages/systemInformationForm");
        assertThat(response.getStatus()).isEqualTo(422);
        SystemInformationPages.Form page = page();
        assertThat(page.form().startError()).isEqualTo("The date is not valid.");
        assertThat(page.form().endError()).isEqualTo("The date is not valid.");
        org.mockito.Mockito.verifyNoInteractions(command);
    }

    @Test
    void aChangedCurrentMessageLeadsBackToTheOverviewAndAChangedOldMessageToItsDetail() {
        var original = message(SystemInformationStatus.CURRENT);
        when(query.findById(ID, ADMIN)).thenReturn(java.util.Optional.of(original));
        var draft = ArgumentCaptor.forClass(SystemInformationDraft.class);
        when(command.edit(eq(ID), eq(3L), draft.capture(), eq(ADMIN))).thenReturn(original);

        // The date of the message is unchanged, so its exact timestamp stays.
        var target = controller.edit(ID, form("2026-12-24", null), noErrors(), model, request, response);

        assertThat(target).isEqualTo("redirect:/admin/system-information");
        assertThat(draft.getValue().start()).isEqualTo(original.getStart());

        when(command.edit(eq(ID), eq(3L), any(), eq(ADMIN))).thenReturn(message(SystemInformationStatus.ARCHIVED));
        assertThat(controller.edit(ID, form(null, null), noErrors(), model, request, response))
                .isEqualTo("redirect:/admin/system-information/" + ID);
    }

    @Test
    void aRejectedChangeShowsTheViolationsWith422() {
        when(query.findById(ID, ADMIN)).thenReturn(java.util.Optional.of(message(SystemInformationStatus.CURRENT)));
        when(command.edit(eq(ID), any(), any(), eq(ADMIN))).thenThrow(new InvalidSystemInformationException(List.of(
                new SystemInformationViolation("end", SystemInformationViolation.PERIOD, "period"))));

        var target = controller.edit(ID, form(null, null), noErrors(), model, request, response);

        assertThat(target).isEqualTo("admin/pages/systemInformationForm");
        assertThat(response.getStatus()).isEqualTo(422);
        SystemInformationPages.Form page = page();
        assertThat(page.form().endError()).isEqualTo("The end must be after the start.");
        assertThat(page.form().action()).isEqualTo("/admin/system-information/" + ID);
    }

    @Test
    void anInvalidDateOfAChangeIsRejectedWithoutCallingTheUseCase() {
        when(query.findById(ID, ADMIN)).thenReturn(java.util.Optional.of(message(SystemInformationStatus.CURRENT)));

        var target = controller.edit(ID, form(null, null), errors("endDate"), model, request, response);

        assertThat(target).isEqualTo("admin/pages/systemInformationForm");
        assertThat(response.getStatus()).isEqualTo(422);
        org.mockito.Mockito.verifyNoInteractions(command);
    }

    @Test
    void aConflictShowsTheFormAgainWithAnErrorToast() {
        when(query.findById(ID, ADMIN)).thenReturn(java.util.Optional.of(message(SystemInformationStatus.CURRENT)));
        when(command.edit(eq(ID), any(), any(), eq(ADMIN))).thenThrow(new SystemInformationConflictException("changed"));

        var target = controller.edit(ID, form(null, null), noErrors(), model, request, response);

        assertThat(target).isEqualTo("admin/pages/systemInformationForm");
        assertThat(response.getStatus()).isEqualTo(409);
        verify(notifications).addRequestToast(request, NotificationSeverity.ERROR, "System information",
                "Somebody changed the system information in the meantime. Reload the page and enter your change again.");
    }

    @Test
    void theCurrentMessageIsDeletedAndTheDeletionConfirmedAfterTheRedirect() {
        when(command.withdraw(ADMIN)).thenReturn(java.util.Optional.of(message(SystemInformationStatus.ARCHIVED)));

        assertThat(controller.delete(request)).isEqualTo("redirect:/admin/system-information");

        assertThat(request.getAttribute(org.springframework.web.servlet.View.RESPONSE_STATUS_ATTRIBUTE))
                .isEqualTo(org.springframework.http.HttpStatus.SEE_OTHER);
    }

    @Test
    void deletingWithoutACurrentMessageEndsInTheNotFoundPage() {
        when(command.withdraw(ADMIN)).thenReturn(java.util.Optional.empty());

        assertThatThrownBy(() -> controller.delete(request)).isInstanceOf(SystemInformationNotFoundException.class);
    }
}
