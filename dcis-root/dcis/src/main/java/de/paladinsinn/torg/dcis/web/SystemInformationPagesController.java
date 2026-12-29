/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.application.paging.PageSize;
import de.paladinsinn.torg.core.application.systeminformation.InvalidSystemInformationException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationAccessDeniedException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCaller;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCommand;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationConflictException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationNotFoundException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationPage;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationQuery;
import de.paladinsinn.torg.core.content.systeminformation.web.SystemInformationDetailView;
import de.paladinsinn.torg.core.content.systeminformation.web.SystemInformationForm;
import de.paladinsinn.torg.core.content.systeminformation.web.SystemInformationFormView;
import de.paladinsinn.torg.core.content.systeminformation.web.SystemInformationRow;
import de.paladinsinn.torg.core.content.systeminformation.web.SystemInformationTexts;
import de.paladinsinn.torg.core.content.systeminformation.web.SystemInformationViews;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformation;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformationViolation;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.ProfileSystemInformationAuthorResolver;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.Notice;
import de.paladinsinn.torg.dcis.web.model.Paging;
import de.paladinsinn.torg.dcis.web.model.SystemInformationPageView;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.UUID;
import java.util.function.Function;

/**
 * The admin pages of the system information (ADR-059): the current message, the history of the old messages, one
 * message, and the forms to create and change a message. The shared fragments of {@code torg-content} render the
 * content; this controller supplies the frame, the zone of the user, the CSRF token, and the notifications as toasts.
 * Only the role {@code ADMIN} may open the pages: the controller checks it, and the use cases check it again.
 */
@Controller
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "torg.system-information", name = "enabled", havingValue = "true")
public class SystemInformationPagesController {
    /** The page size of the history without a choice of the reader (ADR-054). */
    static final int PAGE_SIZE = PageSize.HISTORY.limit();
    private static final String BASE = Frame.SYSTEM_INFORMATION;
    private static final String HISTORY = BASE + "/history";
    private static final String NEW = BASE + "/new";
    private static final String VIEW = "dcis/pages/systemInformation";
    private static final String BY_ID = BASE + "/{id:" + PageSupport.UUID_PATTERN + "}";

    private final SystemInformationQuery query;
    private final SystemInformationCommand command;
    private final SystemInformationViews views;
    private final OperativeCallerFactory callers;
    private final UserProfileQuery profiles;
    private final FactionSelection selection;
    private final DcisViewMapper frames;
    private final UserTime userTime;
    private final MessageLocalizer t;

    /**
     * @param authentication the signed in user.
     * @param request        the request.
     * @param model          the model.
     * @return the page of the current message, or the page that offers to create one.
     */
    @GetMapping({BASE, BASE + "/"})
    public String current(final Authentication authentication, final HttpServletRequest request, final Model model) {
        var caller = admin(authentication);
        var frame = frame(request, caller);
        var current = query.findCurrent().orElse(null);
        var detail = current == null ? null : views.detail(current, userTime::dateTime, BASE + "/" + current.getId()
                + "/edit", BASE + "/delete", BASE, frame.csrf() == null ? null : frame.csrf().parameterName(),
                frame.csrf() == null ? null : frame.csrf().token());
        model.addAttribute("view", page(frame, "current", detail, null, null, null));
        return VIEW;
    }

    /**
     * @param page           the page of the history, starting at 1.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param model          the model.
     * @return the list of the old messages.
     */
    @GetMapping(HISTORY)
    public String history(@RequestParam(defaultValue = "1") final int page, final Authentication authentication,
                          final HttpServletRequest request, final Model model) {
        var caller = admin(authentication);
        SystemInformationPage found = query.findHistory(Math.max(page, 1) - 1, PageSizes.resolve(request).size(PageSize.HISTORY).limit(),
                systemCaller(caller));
        var rows = found.content().stream()
                .map(message -> views.row(message, userTime::dateTime, BASE + "/" + message.getId(),
                        BASE + "/" + message.getId() + "/edit"))
                .toList();
        var paging = PageSizes.paging(found.page() + 1, found.totalPages(), found.totalElements(), found.size(),
                number -> HISTORY + "?page=" + number);
        model.addAttribute("view", page(frame(request, caller), "history", null, null, rows, paging));
        return VIEW;
    }

    /**
     * @param id             the id of the message, current or old.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param model          the model.
     * @return the detail page of the message.
     */
    @GetMapping(BY_ID)
    public String detail(@PathVariable final UUID id, final Authentication authentication,
                         final HttpServletRequest request, final Model model) {
        var caller = admin(authentication);
        var frame = frame(request, caller);
        var message = find(id, caller);
        var detail = views.detail(message, userTime::dateTime, BASE + "/" + id + "/edit", BASE + "/delete",
                message.isCurrent() ? BASE : HISTORY, frame.csrf() == null ? null : frame.csrf().parameterName(),
                frame.csrf() == null ? null : frame.csrf().token());
        model.addAttribute("view", page(frame, message.isCurrent() ? "current" : "", detail, null, null, null));
        return VIEW;
    }

    /**
     * @param authentication the signed in user.
     * @param request        the request.
     * @param model          the model.
     * @return the empty form of a new message.
     */
    @GetMapping(NEW)
    public String newForm(final Authentication authentication, final HttpServletRequest request, final Model model) {
        var caller = admin(authentication);
        model.addAttribute("view", form(frame(request, caller), "new", views.form(null, userTime.zone()), NEW, BASE,
                List.of()));
        return VIEW;
    }

    /**
     * @param form           the submitted fields.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the current message, or the form with the errors.
     */
    @PostMapping(NEW)
    public String create(@ModelAttribute final SystemInformationForm form, final Authentication authentication,
                         final HttpServletRequest request, final HttpServletResponse response, final Model model) {
        var caller = admin(authentication);
        try {
            command.publish(views.draft(form, userTime.zone(), null), systemCaller(caller));
            return PageSupport.redirect(request, BASE);
        } catch (InvalidSystemInformationException invalid) {
            response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
            model.addAttribute("view", form(frame(request, caller), "new", form, NEW, BASE,
                    invalid.violations()));
            return VIEW;
        }
    }

    /**
     * @param id             the id of the message, current or old.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param model          the model.
     * @return the form of the message.
     */
    @GetMapping(BY_ID + "/edit")
    public String editForm(@PathVariable final UUID id, final Authentication authentication,
                           final HttpServletRequest request, final Model model) {
        var caller = admin(authentication);
        var message = find(id, caller);
        model.addAttribute("view", form(frame(request, caller), "", views.form(message, userTime.zone()),
                BASE + "/" + id + "/edit", BASE + "/" + id, List.of()));
        return VIEW;
    }

    /**
     * @param id             the id of the message, current or old.
     * @param form           the submitted fields, with the version that the form showed.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the message, or the form with the errors.
     */
    @PostMapping(BY_ID + "/edit")
    public String edit(@PathVariable final UUID id, @ModelAttribute final SystemInformationForm form,
                       final Authentication authentication, final HttpServletRequest request,
                       final HttpServletResponse response, final Model model) {
        var caller = admin(authentication);
        var original = find(id, caller);
        var target = BASE + "/" + id;
        try {
            command.edit(id, form.getVersion(), views.draft(form, userTime.zone(), original), systemCaller(caller));
            return PageSupport.redirect(request, target);
        } catch (InvalidSystemInformationException invalid) {
            response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
            model.addAttribute("view", form(frame(request, caller), "", form, target + "/edit", target,
                    invalid.violations()));
            return VIEW;
        } catch (SystemInformationConflictException conflict) {
            return PageSupport.redirect(request, target, Notice.SYSTEM_INFORMATION_CONFLICT);
        }
    }

    /**
     * Deletes the current message after the confirmation of the modal; it stays stored as an old message.
     *
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @return a redirect to the page of the current message.
     */
    @PostMapping(BASE + "/delete")
    public String delete(final Authentication authentication, final HttpServletRequest request,
                         final HttpServletResponse response) {
        var caller = admin(authentication);
        if (command.withdraw(systemCaller(caller)).isEmpty()) {
            return NoticeRedirects.notFound(request, response);
        }
        return PageSupport.redirect(request, BASE);
    }

    private SystemInformation find(final UUID id, final OperativeCaller caller) {
        return query.findById(id, systemCaller(caller)).orElseThrow(() -> new SystemInformationNotFoundException(id));
    }

    private OperativeCaller admin(final Authentication authentication) {
        var caller = callers.from(authentication);
        if (!caller.roles().contains(DcisViewMapper.ADMIN_ROLE)) {
            throw new SystemInformationAccessDeniedException(
                    "The user " + caller.logId() + " is no administrator.");
        }
        return caller;
    }

    /**
     * The caller of the system information use cases. The author of a message is the display name of the profile of
     * the caller, else the user name of the login (ADR-059).
     */
    private SystemInformationCaller systemCaller(final OperativeCaller caller) {
        var name = displayName(profiles.findOwn(caller).map(UserProfile::getName).orElse(null), caller.name());
        return new SystemInformationCaller(name, caller.roles().contains(DcisViewMapper.ADMIN_ROLE));
    }

    /**
     * @param profileName the name in the profile; may be {@code null} or blank.
     * @param userName    the user name of the login.
     * @return the profile name if it has text, else the user name.
     */
    static String displayName(final String profileName, final String userName) {
        return ProfileSystemInformationAuthorResolver.displayName(profileName, userName);
    }

    private Frame frame(final HttpServletRequest request, final OperativeCaller caller) {
        return frames.frame(request, caller, selection.current(request));
    }

    private SystemInformationPageView page(final Frame frame, final String active,
                                           final SystemInformationDetailView detail,
                                           final SystemInformationFormView form,
                                           final List<SystemInformationRow> rows, final Paging paging) {
        return new SystemInformationPageView(frame, t.text("system-information.menu"), texts(), frame.url(BASE),
                frame.url(HISTORY), frame.url(NEW), active, detail, form, rows, paging);
    }

    private SystemInformationPageView form(final Frame frame, final String active, final SystemInformationForm shown,
                                           final String action, final String cancel,
                                           final List<SystemInformationViolation> violations) {
        var csrf = frame.csrf();
        var view = views.formView(shown, frame.url(action), frame.url(cancel), violations, texts(),
                csrf == null ? null : csrf.parameterName(), csrf == null ? null : csrf.token());
        return page(frame, active, null, view, null, null);
    }

    private Function<String, String> texts() {
        return SystemInformationTexts.forLocale(t.locale());
    }
}
