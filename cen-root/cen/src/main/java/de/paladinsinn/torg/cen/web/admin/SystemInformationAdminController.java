/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.admin;

import de.paladinsinn.torg.cen.security.AdminRole;
import de.paladinsinn.torg.cen.web.AccountMenus;
import de.paladinsinn.torg.cen.web.CenFrame;
import de.paladinsinn.torg.cen.web.CenFrames;
import de.paladinsinn.torg.cen.web.Paging;
import de.paladinsinn.torg.cen.web.admin.SystemInformationPage.Tab;
import de.paladinsinn.torg.core.application.systeminformation.InvalidSystemInformationException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCaller;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCommand;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationConflictException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationQuery;
import de.paladinsinn.torg.core.content.message.ToastSeverity;
import de.paladinsinn.torg.core.content.systeminformation.web.SystemInformationDetailView;
import de.paladinsinn.torg.core.content.systeminformation.web.SystemInformationForm;
import de.paladinsinn.torg.core.content.systeminformation.web.SystemInformationTexts;
import de.paladinsinn.torg.core.content.systeminformation.web.SystemInformationViews;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformation;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformationViolation;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;
import java.util.UUID;
import java.util.function.Function;

/**
 * The admin pages of the system information (ADR-059, ADR-065): the current message, the history of the old messages,
 * one message, and the forms to create and change a message, with the routes of the DCIS. The shared fragments of
 * {@code torg-content} render the content. The filter chain opens the pages to the role {@code admin} only, and the
 * use cases check the role again. Every change is a form with CSRF token that redirects after success; an invalid form
 * is shown again with its errors. Dates count in the time zone of the user profile (ADR-044).
 */
@Controller
@RequestMapping(AccountMenus.SYSTEM_INFORMATION)
@RequiredArgsConstructor
public class SystemInformationAdminController {
    /** The page size of the history. */
    static final int PAGE_SIZE = 12;
    /** The template of the pages. */
    static final String VIEW = "cen/pages/systemInformation";

    private static final String BASE = AccountMenus.SYSTEM_INFORMATION;
    private static final String PAGE = "page";
    private static final String RESULT = "systemInformationResult";
    private static final String DELETE = BASE + "/delete";
    private static final String EDIT = "/edit";
    private static final String CONFLICT = "system-information.notice.conflict";
    private static final String BY_ID =
            "/{id:[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}}";

    private final SystemInformationQuery query;
    private final SystemInformationCommand command;
    private final SystemInformationViews views;
    private final UserProfileQuery profiles;
    private final SecurityCallerFactory callers;
    private final CenFrames frames;
    private final UserTime time;

    /**
     * @param request the request.
     * @param model   the model with the result of the last action.
     * @return the page of the current message, or the page that offers to create one.
     */
    @GetMapping
    public String current(final HttpServletRequest request, final Model model) {
        CenFrame frame = frame(request);
        return show(model, frame, Tab.CURRENT, query.findCurrent()
                .map(message -> detail(frame, message, BASE)).orElse(null));
    }

    /**
     * @param page           the page of the history, starting at 1.
     * @param authentication the signed-in admin.
     * @param request        the request.
     * @param model          the model.
     * @return the list of the old messages.
     */
    @GetMapping("/history")
    public String history(@RequestParam(name = "page", defaultValue = "1") final int page,
                          final Authentication authentication, final HttpServletRequest request, final Model model) {
        CenFrame frame = frame(request);
        var found = query.findHistory(Math.max(page, 1) - 1, PAGE_SIZE, caller(authentication));
        var rows = found.content().stream()
                .map(message -> views.row(message, time::dateTime, url(frame, message), url(frame, message) + EDIT))
                .toList();
        model.addAttribute(PAGE, new SystemInformationPage(frame, texts(), Tab.HISTORY, null, null, null, null, rows,
                Paging.of(found.page() + 1, found.totalPages(),
                        number -> frame.ctx() + Tab.HISTORY.path() + "?page=" + number)));
        return VIEW;
    }

    /**
     * @param id             the id of the message, current or old.
     * @param authentication the signed-in admin.
     * @param request        the request.
     * @param model          the model with the result of the last action.
     * @return the page of the message.
     */
    @GetMapping(BY_ID)
    public String detail(@PathVariable("id") final UUID id, final Authentication authentication,
                         final HttpServletRequest request, final Model model) {
        CenFrame frame = frame(request);
        SystemInformation message = find(id, authentication);
        return show(model, frame, message.isCurrent() ? Tab.CURRENT : null,
                detail(frame, message, message.isCurrent() ? BASE : Tab.HISTORY.path()));
    }

    /**
     * @param request the request.
     * @param model   the model.
     * @return the empty form of a new message.
     */
    @GetMapping("/new")
    public String newForm(final HttpServletRequest request, final Model model) {
        return form(model, frame(request), Tab.NEW, Tab.NEW.path(), BASE, views.form(null, time.zone()), List.of());
    }

    /**
     * @param form           the sent form.
     * @param binding        the errors of the date fields.
     * @param authentication the signed-in admin.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @param redirect       the result for the next page.
     * @return a redirect to the current message, or the form with its errors.
     */
    @PostMapping("/new")
    public String create(@ModelAttribute("form") final SystemInformationForm form, final BindingResult binding,
                         final Authentication authentication, final HttpServletRequest request,
                         final HttpServletResponse response, final Model model, final RedirectAttributes redirect) {
        List<SystemInformationViolation> violations = dates(binding);
        if (violations.isEmpty()) {
            try {
                command.publish(views.draft(form, time.zone(), null), caller(authentication));
                return redirect(redirect, "system-information.notice.saved", BASE);
            } catch (InvalidSystemInformationException invalid) {
                violations = invalid.violations();
            }
        }
        response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
        return form(model, frame(request), Tab.NEW, Tab.NEW.path(), BASE, form, violations);
    }

    /**
     * @param id             the id of the message, current or old.
     * @param authentication the signed-in admin.
     * @param request        the request.
     * @param model          the model.
     * @return the form of the message.
     */
    @GetMapping(BY_ID + EDIT)
    public String editForm(@PathVariable("id") final UUID id, final Authentication authentication,
                           final HttpServletRequest request, final Model model) {
        SystemInformation message = find(id, authentication);
        String target = BASE + "/" + id;
        return form(model, frame(request), null, target + EDIT, target, views.form(message, time.zone()), List.of());
    }

    /**
     * @param id             the id of the message, current or old.
     * @param form           the sent form with the version that the admin saw.
     * @param binding        the errors of the date fields.
     * @param authentication the signed-in admin.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @param redirect       the result for the next page.
     * @return a redirect to the message, also after a change of another admin in the meantime, or the form with its
     *         errors.
     */
    @PostMapping(BY_ID + EDIT)
    @SuppressWarnings("java:S107") // the arguments of a form post of Spring MVC
    public String edit(@PathVariable("id") final UUID id, @ModelAttribute("form") final SystemInformationForm form,
                       final BindingResult binding, final Authentication authentication,
                       final HttpServletRequest request, final HttpServletResponse response, final Model model,
                       final RedirectAttributes redirect) {
        SystemInformation original = find(id, authentication);
        String target = BASE + "/" + id;
        List<SystemInformationViolation> violations = dates(binding);
        if (violations.isEmpty()) {
            try {
                command.edit(id, form.getVersion(), views.draft(form, time.zone(), original), caller(authentication));
                return redirect(redirect, "system-information.notice.saved", target);
            } catch (InvalidSystemInformationException invalid) {
                violations = invalid.violations();
            } catch (SystemInformationConflictException conflict) {
                return redirect(redirect, CONFLICT, target);
            }
        }
        response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
        return form(model, frame(request), null, target + EDIT, target, form, violations);
    }

    /**
     * Deletes the current message; it stays stored as an old message.
     *
     * @param authentication the signed-in admin.
     * @param redirect       the result for the next page.
     * @return a redirect to the page of the current message; {@code 404} without a current message.
     */
    @PostMapping("/delete")
    public String delete(final Authentication authentication, final RedirectAttributes redirect) {
        if (command.withdraw(caller(authentication)).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return redirect(redirect, "system-information.notice.deleted", BASE);
    }

    private SystemInformation find(final UUID id, final Authentication authentication) {
        return query.findById(id, caller(authentication))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    /** The author of a message is the name of the user profile, else the user name of the login (ADR-059). */
    private SystemInformationCaller caller(final Authentication authentication) {
        String name = profiles.findOwn(callers.from(authentication)).map(UserProfile::getName)
                .filter(found -> !found.isBlank()).orElseGet(authentication::getName);
        return new SystemInformationCaller(name, AdminRole.isHeldBy(authentication));
    }

    private CenFrame frame(final HttpServletRequest request) {
        CenFrame frame = frames.frame(request, time.locale(), null, null, false);
        return frame.withTitle(frame.t().text("system-information.title"));
    }

    private static String url(final CenFrame frame, final SystemInformation message) {
        return frame.ctx() + BASE + "/" + message.getId();
    }

    private SystemInformationDetailView detail(final CenFrame frame, final SystemInformation message,
                                               final String back) {
        return views.detail(message, time::dateTime, url(frame, message) + EDIT, frame.ctx() + DELETE,
                frame.ctx() + back, frame.account().csrfName(), frame.account().csrfToken());
    }

    private String show(final Model model, final CenFrame frame, final Tab tab,
                        final SystemInformationDetailView detail) {
        Function<String, String> texts = texts();
        String result = (String) model.getAttribute(RESULT);
        model.addAttribute(PAGE, new SystemInformationPage(frame, texts, tab,
                result == null ? null : texts.apply(result),
                CONFLICT.equals(result) ? ToastSeverity.WARNING : ToastSeverity.SUCCESS, detail, null, null, null));
        return VIEW;
    }

    private String form(final Model model, final CenFrame frame, final Tab tab, final String action,
                        final String cancel, final SystemInformationForm form,
                        final List<SystemInformationViolation> violations) {
        Function<String, String> texts = texts();
        model.addAttribute(PAGE, new SystemInformationPage(frame, texts, tab, null, null, null,
                views.formView(form, frame.ctx() + action, frame.ctx() + cancel, violations, texts,
                        frame.account().csrfName(), frame.account().csrfToken()), null, null));
        return VIEW;
    }

    private static String redirect(final RedirectAttributes redirect, final String result, final String target) {
        redirect.addFlashAttribute(RESULT, result);
        return "redirect:" + target;
    }

    /** A date field that holds no date; the browser never sends one, another client may. */
    private static List<SystemInformationViolation> dates(final BindingResult binding) {
        return binding.getFieldErrors().stream().map(FieldError::getField)
                .map(field -> new SystemInformationViolation("startDate".equals(field) ? "start" : "end",
                        SystemInformationViolation.DATE_TIME, field))
                .toList();
    }

    private Function<String, String> texts() {
        return SystemInformationTexts.forLocale(time.locale());
    }
}
