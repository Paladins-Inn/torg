/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.codex.application.port.in.NotificationSeverity;
import de.paladinsinn.torg.codex.systeminformation.CodexSystemInformationCallers;
import de.paladinsinn.torg.codex.web.paging.PageSizeChoice;
import de.paladinsinn.torg.codex.web.notification.WebNotificationSupport;
import de.paladinsinn.torg.core.application.paging.PageSize;
import de.paladinsinn.torg.core.application.paging.PageSizeSelector;
import de.paladinsinn.torg.core.application.systeminformation.InvalidSystemInformationException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationAccessDeniedException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCaller;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCommand;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationConflictException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationNotFoundException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationPage;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationQuery;
import de.paladinsinn.torg.core.content.paging.PagerLinks;
import de.paladinsinn.torg.core.content.systeminformation.web.SystemInformationForm;
import de.paladinsinn.torg.core.content.systeminformation.web.SystemInformationTexts;
import de.paladinsinn.torg.core.content.systeminformation.web.SystemInformationViews;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformation;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformationViolation;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/**
 * Admin pages of the system information in the Torg Codex (ADR-059): the current message, a form for a new or changed
 * message, the history of the old messages, and the detail of one message. The pages use the shared fragments of
 * {@code torg-content}. Only users with the authority {@code torg.system-information.admin-authority}
 * ({@code ROLE_CHIEF_EDITOR}) may use them; everybody else gets the denied page with {@code 403}. All changes are
 * CSRF-protected form posts that redirect after success and confirm with a toast. Dates are shown and entered in the
 * time zone of the browser, or in UTC if the browser has not sent it (ADR-044); the application stores UTC.
 * Thin controller: the rules live in the use cases.
 */
@Controller
@ConditionalOnProperty(prefix = "torg.system-information", name = "enabled", havingValue = "true")
class SystemInformationAdminController {
    static final String PATH = "/admin/system-information";
    private static final String MODEL = "page";
    private static final String ID = "/{id:[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}}";
    private static final String TITLE = "System information";

    private final SystemInformationQuery query;
    private final SystemInformationCommand command;
    private final SystemInformationViews views;
    private final CodexSystemInformationCallers callers;
    private final EditorialChrome chromes;
    private final WebNotificationSupport notifications;
    private final UserTime time;
    private final Function<String, String> text = SystemInformationTexts.forLocale(Locale.ENGLISH);

    // Explicit constructor: the user time is narrowed to the language of the admin pages, which Lombok cannot express.
    SystemInformationAdminController(final SystemInformationQuery query, final SystemInformationCommand command,
                                     final SystemInformationViews views, final CodexSystemInformationCallers callers,
                                     final EditorialChrome chromes, final WebNotificationSupport notifications,
                                     final UserTime userTime) {
        this.query = query;
        this.command = command;
        this.views = views;
        this.callers = callers;
        this.chromes = chromes;
        this.notifications = notifications;
        // The admin pages are English like the rest of the Codex UI; the zone stays that of the request.
        this.time = userTime.withZone(null, Locale.ENGLISH);
    }

    @GetMapping(PATH)
    String overview(final Model model, final HttpServletRequest request) {
        admin();
        var chrome = chrome(request);
        var current = query.findCurrent().map(message -> views.detail(message, time::dateTime, edit(message),
                PATH + "/current/delete", "/admin", csrfParameter(chrome), csrfToken(chrome))).orElse(null);
        model.addAttribute(MODEL, new SystemInformationPages.Overview(chrome, text, current));
        return "admin/pages/systemInformation";
    }

    @GetMapping(PATH + "/history")
    String history(@RequestParam(defaultValue = "1") final int page, final Model model,
                   final HttpServletRequest request) {
        var caller = admin();
        var choice = PageSizeChoice.of(request, PageSize.LIST);
        var result = query.findHistory(Math.max(page, 1) - 1, choice.size().limit(), caller);
        var rows = result.content().stream()
                .map(message -> views.row(message, time::dateTime, PATH + "/" + message.getId(), edit(message)))
                .toList();
        model.addAttribute(MODEL, new SystemInformationPages.History(chrome(request), text, rows, pager(result, choice)));
        return "admin/pages/systemInformationHistory";
    }

    @GetMapping(PATH + ID)
    String detail(@PathVariable final UUID id, final Model model, final HttpServletRequest request) {
        var caller = admin();
        var message = query.findById(id, caller).orElseThrow(() -> new SystemInformationNotFoundException(id));
        var chrome = chrome(request);
        var view = views.detail(message, time::dateTime, edit(message), PATH + "/current/delete",
                message.isCurrent() ? PATH : PATH + "/history", csrfParameter(chrome), csrfToken(chrome));
        model.addAttribute(MODEL, new SystemInformationPages.Detail(chrome, text, view));
        return "admin/pages/systemInformationDetail";
    }

    @GetMapping(PATH + "/new")
    String newForm(final Model model, final HttpServletRequest request) {
        admin();
        return form(model, request, text.apply("system-information.title.new"), PATH, new SystemInformationForm(),
                List.of());
    }

    @PostMapping(PATH)
    String publish(@ModelAttribute final SystemInformationForm form, final BindingResult binding, final Model model,
                   final HttpServletRequest request, final HttpServletResponse response) {
        var caller = admin();
        var problems = dateProblems(binding);
        if (problems.isEmpty()) {
            try {
                command.publish(views.draft(form, time.zone(), null), caller);
                return redirect(request, PATH);
            } catch (InvalidSystemInformationException invalid) {
                problems = invalid.violations();
            }
        }
        response.setStatus(HttpStatus.UNPROCESSABLE_ENTITY.value());
        return form(model, request, text.apply("system-information.title.new"), PATH, form, problems);
    }

    @GetMapping(PATH + ID + "/edit")
    String editForm(@PathVariable final UUID id, final Model model, final HttpServletRequest request) {
        var caller = admin();
        var message = query.findById(id, caller).orElseThrow(() -> new SystemInformationNotFoundException(id));
        return form(model, request, text.apply("system-information.title.edit"), PATH + "/" + id,
                views.form(message, time.zone()), List.of());
    }

    @PostMapping(PATH + ID)
    String edit(@PathVariable final UUID id, @ModelAttribute final SystemInformationForm form,
                final BindingResult binding, final Model model, final HttpServletRequest request,
                final HttpServletResponse response) {
        var caller = admin();
        var original = query.findById(id, caller).orElseThrow(() -> new SystemInformationNotFoundException(id));
        var problems = dateProblems(binding);
        var action = PATH + "/" + id;
        if (problems.isEmpty()) {
            try {
                var changed = command.edit(id, form.getVersion(),
                        views.draft(form, time.zone(), original), caller);
                return redirect(request, changed.isCurrent() ? PATH : action);
            } catch (InvalidSystemInformationException invalid) {
                problems = invalid.violations();
            } catch (SystemInformationConflictException conflict) {
                response.setStatus(HttpStatus.CONFLICT.value());
                notifications.addRequestToast(request, NotificationSeverity.ERROR, TITLE,
                        text.apply("system-information.notice.conflict"));
                return form(model, request, text.apply("system-information.title.edit"), action, form, List.of());
            }
        }
        response.setStatus(HttpStatus.UNPROCESSABLE_ENTITY.value());
        return form(model, request, text.apply("system-information.title.edit"), action, form, problems);
    }

    @PostMapping(PATH + "/current/delete")
    String delete(final HttpServletRequest request) {
        var caller = admin();
        if (command.withdraw(caller).isEmpty()) {
            throw new SystemInformationNotFoundException(new UUID(0, 0));
        }
        return redirect(request, PATH);
    }

    @ExceptionHandler(SystemInformationAccessDeniedException.class)
    String denied(final Model model, final HttpServletRequest request, final HttpServletResponse response) {
        response.setStatus(HttpStatus.FORBIDDEN.value());
        model.addAttribute(MODEL, chromes.of("Not allowed", request));
        return "admin/pages/catalogDenied";
    }

    @ExceptionHandler(SystemInformationNotFoundException.class)
    String notFound(final Model model, final HttpServletRequest request, final HttpServletResponse response) {
        response.setStatus(HttpStatus.NOT_FOUND.value());
        model.addAttribute(MODEL, chromes.of("Not found", request));
        return "admin/pages/catalogNotFound";
    }

    private String form(final Model model, final HttpServletRequest request, final String heading,
                        final String action, final SystemInformationForm form,
                        final List<SystemInformationViolation> problems) {
        var chrome = chrome(request);
        var view = views.formView(form, action, PATH, problems, text, csrfParameter(chrome), csrfToken(chrome));
        model.addAttribute(MODEL, new SystemInformationPages.Form(chrome, text, heading, view));
        return "admin/pages/systemInformationForm";
    }

    /** A change answers with "303 See Other", so the browser loads the target with GET. */
    private static String redirect(final HttpServletRequest request, final String target) {
        request.setAttribute(View.RESPONSE_STATUS_ATTRIBUTE, HttpStatus.SEE_OTHER);
        return "redirect:" + target;
    }

    /** @return the caller; a caller who is no admin ends in the denied page. */
    private SystemInformationCaller admin() {
        var caller = callers.current();
        if (!caller.admin()) {
            throw new SystemInformationAccessDeniedException("Only an admin may use the system information.");
        }
        return caller;
    }

    private EditorialViews.Chrome chrome(final HttpServletRequest request) {
        return chromes.of(TITLE, request);
    }

    private List<SystemInformationViolation> dateProblems(final BindingResult binding) {
        var problems = new ArrayList<SystemInformationViolation>();
        for (var field : Map.of("startDate", "start", "endDate", "end").entrySet()) {
            if (binding.hasFieldErrors(field.getKey())) {
                problems.add(new SystemInformationViolation(field.getValue(), SystemInformationViolation.DATE_TIME,
                        text.apply("system-information.violation.date-time")));
            }
        }
        return problems;
    }

    private static String edit(final SystemInformation message) {
        return PATH + "/" + message.getId() + "/edit";
    }

    private static String csrfParameter(final EditorialViews.Chrome chrome) {
        return chrome.csrf() == null ? null : chrome.csrf().parameterName();
    }

    private static String csrfToken(final EditorialViews.Chrome chrome) {
        return chrome.csrf() == null ? null : chrome.csrf().token();
    }

    private static SystemInformationPages.Pager pager(final SystemInformationPage result, final PageSizeChoice choice) {
        PagerLinks links = PagerLinks.of(result.page() + 1, result.totalPages(), page -> link(page, choice));
        long first = (long) result.page() * result.size() + 1;
        long last = Math.min(result.totalElements(), first + result.size() - 1);
        var sizes = new PageSizeSelector(choice.size(), choice.explicit(), result.totalElements(), Map.of());
        return new SystemInformationPages.Pager(links.page(), links.pages(), links.links(), links.firstUrl(),
                links.previousUrl(), links.nextUrl(), links.lastUrl(),
                result.totalElements() == 0 ? "" : "Showing " + first + "–" + last + " of " + result.totalElements(),
                sizes, PageSizeChoice.options(), sizes.isCut() ? "All shows at most " + PageSize.MAX_LIMIT
                        + " messages on a page. Use the page links for the rest." : null);
    }

    private static String link(final int page, final PageSizeChoice choice) {
        return PATH + "/history?page=" + page + choice.linkParameter();
    }
}
