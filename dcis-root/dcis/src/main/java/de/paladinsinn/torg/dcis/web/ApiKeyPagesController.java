/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.time.FormResult;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import de.paladinsinn.torg.dcis.application.port.in.ApiKeyChange;
import de.paladinsinn.torg.dcis.application.port.in.ApiKeyCommand;
import de.paladinsinn.torg.dcis.application.port.in.ApiKeyDetails;
import de.paladinsinn.torg.dcis.application.port.in.ApiKeyNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.ApiKeyQuery;
import de.paladinsinn.torg.dcis.application.port.in.ApiKeyVisibility;
import de.paladinsinn.torg.dcis.application.port.in.InvalidApiKeyException;
import de.paladinsinn.torg.dcis.application.port.in.IssuedApiKey;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.domain.model.ApiKey;
import de.paladinsinn.torg.dcis.domain.model.ApiKeyLifetime;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.ViolationMessages;
import de.paladinsinn.torg.dcis.web.model.ApiKeyCreatedView;
import de.paladinsinn.torg.dcis.web.model.ApiKeyFormView;
import de.paladinsinn.torg.dcis.web.model.ApiKeysView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.View;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.Period;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The API keys of a user profile in the UI (ADR-061): the API keys tab of the profile page (a fragment that HTMX loads),
 * the form of a new key, the page that shows a new key once, the form that changes a key, and the revocation. Only the
 * owner of the profile creates keys and changes their description, roles, and expiry; only an admin changes the rate
 * limit; the owner, judges, and admins list and revoke them ({@link ApiKeyVisibility}); the use cases check it. The
 * expiry is a date field: the key works until the end of the chosen day in the time zone of the user. A profile that
 * the viewer may not see leads back like a missing one (ADR-056); the keys of another visible profile answer 403 to
 * everybody else.
 */
@Controller
@RequiredArgsConstructor
public class ApiKeyPagesController {
    /** The tab of the profile page that shows the keys. */
    public static final String TAB = "api-keys";
    /** The keys of a profile. */
    static final String KEYS = Frame.USER_PROFILES + "/{id:" + PageSupport.UUID_PATTERN + "}/" + TAB;
    /** One key of a profile. */
    static final String KEY = KEYS + "/{keyId:" + PageSupport.UUID_PATTERN + "}";
    private static final String FRAGMENT = "dcis/fragments/apiKeys";
    private static final String VIEW_FORM = "dcis/pages/apiKeyForm";
    private static final String VIEW_CREATED = "dcis/pages/apiKeyCreated";
    private static final String VIEW_ERROR = "dcis/pages/error";
    private static final String FIELD_DESCRIPTION = "description";
    private static final String FIELD_ROLES = "roles";
    private static final String FIELD_EXPIRES = "expires";
    private static final String FIELD_RATE_LIMIT = "rateLimit";

    private final ApiKeyQuery query;
    private final ApiKeyCommand command;
    private final UserProfileQuery profiles;
    private final OperativeCallerFactory callers;
    private final FactionSelection selection;
    private final DcisViewMapper views;
    private final UserProfileViewMapper profileViews;
    private final UserTime time;
    private final Clock clock;

    /**
     * @param id             the id of the user profile.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param model          the model.
     * @return the fragment of the API keys tab.
     */
    @GetMapping(KEYS)
    public String list(
            @PathVariable final UUID id,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        HiddenProfiles.visible(profiles, id, caller);
        Frame frame = frame(request, caller);
        MessageLocalizer t = frame.t();
        String base = base(frame, id);
        boolean changes = ApiKeyVisibility.editsKeys(id, caller) || ApiKeyVisibility.limitsKeys(caller);
        List<ApiKeysView.Row> rows = query.list(id, caller).stream()
                .map(key -> row(t, base, key, changes)).toList();
        model.addAttribute("view", new ApiKeysView(t, frame.csrf(),
                ApiKeyVisibility.createsKeys(id, caller) ? base + "/new" : null, rows));
        return FRAGMENT;
    }

    /**
     * @param id             the id of the own user profile.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param model          the model.
     * @return the form of a new key.
     */
    @GetMapping(KEYS + "/new")
    public String form(
            @PathVariable final UUID id,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        UserProfile profile = HiddenProfiles.visible(profiles, id, caller);
        if (!ApiKeyVisibility.createsKeys(id, caller)) {
            // Only the owner creates keys; the use case checks it again when the form is sent.
            throw new OperativeAccessDeniedException(caller.logId(), id);
        }
        // The privileged roles are never preselected: the owner chooses them on purpose (least privilege).
        Set<UserRole> preselected = EnumSet.noneOf(UserRole.class);
        profile.getRoles().stream().filter(role -> !ApiKeyLifetime.PRIVILEGED_ROLES.contains(role))
                .forEach(preselected::add);
        Input input = new Input("", preselected, latestDay(preselected).toString(), "");
        model.addAttribute("view", formView(frame(request, caller), id, null, profile, input, true, false,
                new Errors()));
        return VIEW_FORM;
    }

    /**
     * @param id             the id of the own user profile.
     * @param description    what the owner uses the key for.
     * @param roles          the names of the chosen roles; none for a key without a role.
     * @param expires        the last day of the validity ({@code yyyy-MM-dd}) in the zone of the user.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return the page that shows the new key once, or the form with the errors.
     */
    @PostMapping(KEYS)
    @SuppressWarnings("java:S107") // A form handler takes its request parameters and the servlet objects.
    public String create(
            @PathVariable final UUID id,
            @RequestParam(defaultValue = "") final String description,
            @RequestParam(name = FIELD_ROLES, required = false) final List<String> roles,
            @RequestParam(defaultValue = "") final String expires,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        UserProfile profile = HiddenProfiles.visible(profiles, id, caller);
        Frame frame = frame(request, caller);
        MessageLocalizer t = frame.t();
        Input input = new Input(description, UserRole.allOf(roles), expires, "");
        Errors errors = new Errors();
        OffsetDateTime expiry = expiry(input, errors, t);
        if (!errors.isEmpty()) {
            return rejected(response, model, formView(frame, id, null, profile, input, true, false, errors));
        }
        try {
            IssuedApiKey issued = command.create(id, new ApiKeyDetails(description, input.roles(), expiry), caller);
            // The page carries the secret: no cache may keep it (ADR-061).
            response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
            ApiKey key = issued.key();
            model.addAttribute("view", new ApiKeyCreatedView(frame, issued.secret(), key.getPrefix(),
                    key.getDescription(), roleNames(t, key.getRoles()), t.date(key.getExpires()), apiKeyHeader(),
                    tabUrl(frame, id)));
            return VIEW_CREATED;
        } catch (InvalidApiKeyException invalid) {
            errors.addAll(invalid, t, time);
            return rejected(response, model, formView(frame, id, null, profile, input, true, false, errors));
        }
    }

    /**
     * @param id             the id of the user profile.
     * @param keyId          the id of the key.
     * @param authentication the signed in user: the owner of the profile or an admin.
     * @param request        the request.
     * @param model          the model.
     * @return the form that changes the key.
     */
    @GetMapping(KEY + "/edit")
    public String edit(
            @PathVariable final UUID id,
            @PathVariable final UUID keyId,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        UserProfile profile = HiddenProfiles.visible(profiles, id, caller);
        boolean edits = ApiKeyVisibility.editsKeys(id, caller);
        boolean limits = ApiKeyVisibility.limitsKeys(caller);
        if (!edits && !limits) {
            throw new OperativeAccessDeniedException(caller.logId(), id);
        }
        ApiKey key = query.get(id, keyId, caller);
        // A role that the owner lost is no longer offered: saving the form drops it from the key.
        Input input = new Input(key.getDescription(), key.effectiveRoles(profile.getRoles()),
                time.dateField(key.expiresAt(query.lifetime())), Integer.toString(key.getRateLimit()));
        model.addAttribute("view", formView(frame(request, caller), id, key, profile, input, edits, limits,
                new Errors()));
        return VIEW_FORM;
    }

    /**
     * @param id             the id of the user profile.
     * @param keyId          the id of the key.
     * @param description    what the owner uses the key for; owner only.
     * @param roles          the names of the chosen roles; owner only.
     * @param expires        the last day of the validity ({@code yyyy-MM-dd}) in the zone of the user; owner only.
     * @param rateLimit      the most requests per minute, {@code -1} for no limit; admin only.
     * @param authentication the signed in user: the owner of the profile or an admin.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the API keys tab of the profile, or the form with the errors.
     */
    @PostMapping(KEY)
    @SuppressWarnings("java:S107") // A form handler takes its request parameters and the servlet objects.
    public String update(
            @PathVariable final UUID id,
            @PathVariable final UUID keyId,
            @RequestParam(defaultValue = "") final String description,
            @RequestParam(name = FIELD_ROLES, required = false) final List<String> roles,
            @RequestParam(defaultValue = "") final String expires,
            @RequestParam(defaultValue = "") final String rateLimit,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        UserProfile profile = HiddenProfiles.visible(profiles, id, caller);
        boolean edits = ApiKeyVisibility.editsKeys(id, caller);
        boolean limits = ApiKeyVisibility.limitsKeys(caller);
        if (!edits && !limits) {
            throw new OperativeAccessDeniedException(caller.logId(), id);
        }
        ApiKey key = query.get(id, keyId, caller);
        Frame frame = frame(request, caller);
        MessageLocalizer t = frame.t();
        Input input = new Input(description, UserRole.allOf(roles), expires, rateLimit);
        Errors errors = new Errors();
        ApiKeyDetails details = null;
        if (edits) {
            details = new ApiKeyDetails(description, input.roles(), expiry(input, errors, t));
        }
        Integer limit = limits ? rateLimit(rateLimit, errors, t) : null;
        if (!errors.isEmpty()) {
            return rejected(response, model, formView(frame, id, key, profile, input, edits, limits, errors));
        }
        try {
            command.update(id, keyId, new ApiKeyChange(details, limit), caller);
        } catch (InvalidApiKeyException invalid) {
            errors.addAll(invalid, t, time);
            return rejected(response, model, formView(frame, id, key, profile, input, edits, limits, errors));
        }
        request.setAttribute(View.RESPONSE_STATUS_ATTRIBUTE, HttpStatus.SEE_OTHER);
        return "redirect:" + Frame.USER_PROFILES + "/" + id + "?tab=" + TAB;
    }

    /**
     * @param id             the id of the user profile.
     * @param keyId          the id of the key.
     * @param authentication the signed in user.
     * @param request        the request.
     * @return a redirect to the API keys tab of the profile.
     */
    @PostMapping(KEY + "/delete")
    public String revoke(
            @PathVariable final UUID id,
            @PathVariable final UUID keyId,
            final Authentication authentication,
            final HttpServletRequest request) {
        OperativeCaller caller = callers.from(authentication);
        HiddenProfiles.visible(profiles, id, caller);
        command.revoke(id, keyId, caller);
        request.setAttribute(View.RESPONSE_STATUS_ATTRIBUTE, HttpStatus.SEE_OTHER);
        return "redirect:" + Frame.USER_PROFILES + "/" + id + "?tab=" + TAB;
    }

    /**
     * @param exception the unknown profile or key, or a profile that the viewer may not see.
     * @param request   the request.
     * @param response  the response.
     * @return {@code null}: the response leads back with the notification {@code not-found}.
     */
    @ExceptionHandler({UserProfileNotFoundException.class, ApiKeyNotFoundException.class})
    public String notFound(
            final RuntimeException exception, final HttpServletRequest request, final HttpServletResponse response) {
        return NoticeRedirects.notFound(request, response);
    }

    /**
     * @param exception      the denied access: the keys of another user.
     * @param authentication the user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return the 403 page.
     */
    @ExceptionHandler(OperativeAccessDeniedException.class)
    public String forbidden(
            final OperativeAccessDeniedException exception,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        response.setStatus(HttpStatus.FORBIDDEN.value());
        model.addAttribute("view", profileViews.error(frame(request, callers.from(authentication)),
                "error.forbidden.title", "apiKeys.error.forbidden"));
        return VIEW_ERROR;
    }

    /** The expiry: the end of the chosen day in the zone of the user; {@code null} if blank, which the use case
     *  rejects as missing. */
    private OffsetDateTime expiry(final Input input, final Errors errors, final MessageLocalizer t) {
        if (input.expires() == null || input.expires().isBlank()) {
            return null;
        }
        FormResult<OffsetDateTime> day = time.endOfDay(input.expires());
        if (!day.isValid()) {
            errors.add(FIELD_EXPIRES, t.text("apiKeys.form.expires.invalid"));
        }
        return day.value().orElse(null);
    }

    private static Integer rateLimit(final String value, final Errors errors, final MessageLocalizer t) {
        try {
            return Integer.valueOf(value.strip());
        } catch (NumberFormatException invalid) {
            errors.add(FIELD_RATE_LIMIT, t.text(ApiKeyCommand.RATE_LIMIT_RANGE, t.label("field", FIELD_RATE_LIMIT),
                    ApiKey.MAX_RATE_LIMIT));
            return null;
        }
    }

    /**
     * The last day that the date field offers for a key with the roles: the day before the day on which the maximum
     * lifetime ends, in the zone of the user, so the end of the chosen day never passes the maximum.
     */
    private LocalDate latestDay(final Set<UserRole> roles) {
        return query.lifetime().latestExpiry(roles, OffsetDateTime.now(clock)).atZoneSameInstant(time.zone())
                .toLocalDate().minusDays(1);
    }

    private String rejected(final HttpServletResponse response, final Model model, final ApiKeyFormView view) {
        response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
        model.addAttribute("view", view);
        return VIEW_FORM;
    }

    @SuppressWarnings("java:S107") // The form needs the key, the profile, the input, the permissions, and the errors.
    private ApiKeyFormView formView(
            final Frame frame, final UUID id, final ApiKey key, final UserProfile profile, final Input input,
            final boolean edits, final boolean limits, final Errors errors) {
        MessageLocalizer t = frame.t();
        ApiKeyLifetime lifetime = query.lifetime();
        List<ApiKeyFormView.RoleOption> options = new ArrayList<>();
        for (UserRole role : UserRole.values()) {
            if (profile.hasRole(role)) {
                options.add(new ApiKeyFormView.RoleOption(role.name(), roleName(t, role),
                        input.roles().contains(role), ApiKeyLifetime.PRIVILEGED_ROLES.contains(role)));
            }
        }
        String action = key == null ? base(frame, id) : base(frame, id) + "/" + key.getId();
        return new ApiKeyFormView(frame, action, tabUrl(frame, id), key == null ? null : key.getPrefix(),
                edits, input.description(), options, roleNames(t, key == null ? Set.of() : key.getRoles()),
                input.expires(), time.today().toString(), latestDay(Set.of()).toString(),
                t.text("apiKeys.expires.hint", time.zoneId(), time.period(lifetime.standard()),
                        time.period(lifetime.privileged())),
                limits, input.rateLimit(), ApiKey.MAX_RATE_LIMIT, errors.messages(),
                errors.has(FIELD_DESCRIPTION), errors.has(FIELD_ROLES), errors.has(FIELD_EXPIRES),
                errors.has(FIELD_RATE_LIMIT));
    }

    private ApiKeysView.Row row(final MessageLocalizer t, final String base, final ApiKey key, final boolean changes) {
        ApiKeyLifetime lifetime = query.lifetime();
        return new ApiKeysView.Row(key.getId().toString(), key.getPrefix(), key.getDescription(),
                roleNames(t, key.getRoles()), t.date(key.getCreated()), t.date(key.expiresAt(lifetime)),
                t.date(key.getLastUsed()), key.isExpired(OffsetDateTime.now(clock), lifetime),
                key.isRateLimited() ? t.text("apiKeys.rateLimit.value", key.getRateLimit())
                        : t.text("apiKeys.rateLimit.none"),
                changes ? base + "/" + key.getId() + "/edit" : null,
                base + "/" + key.getId() + "/delete", "dcis-revoke-" + key.getId());
    }

    private static String roleNames(final MessageLocalizer t, final Set<UserRole> roles) {
        if (roles.isEmpty()) {
            return t.text("apiKeys.roles.none");
        }
        return roles.stream().sorted().map(role -> roleName(t, role)).collect(Collectors.joining(", "));
    }

    private static String roleName(final MessageLocalizer t, final UserRole role) {
        return t.text("userProfiles.role." + role.getGroup());
    }

    private Frame frame(final HttpServletRequest request, final OperativeCaller caller) {
        return views.frame(request, caller, selection.current(request));
    }

    private static String base(final Frame frame, final UUID id) {
        return frame.ctx() + Frame.USER_PROFILES + "/" + id + "/" + TAB;
    }

    private static String tabUrl(final Frame frame, final UUID id) {
        return frame.ctx() + Frame.USER_PROFILES + "/" + id + "?tab=" + TAB;
    }

    /** The header of the REST API that carries the key; the web layer must not use the API adapters. */
    private static String apiKeyHeader() {
        return "X-API-Key";
    }

    /**
     * The values of the form as entered.
     *
     * @param description the description.
     * @param roles       the chosen roles.
     * @param expires     the date of the expiry field.
     * @param rateLimit   the value of the rate limit field.
     */
    private record Input(String description, Set<UserRole> roles, String expires, String rateLimit) {
    }

    /** The errors of a form, each with its field. */
    private static final class Errors {
        private final List<String> messages = new ArrayList<>();
        private final Set<String> fields = new HashSet<>();

        void add(final String field, final String message) {
            fields.add(field);
            messages.add(message);
        }

        /** The violations of the use case; an expiry beyond the maximum names the maximum as a localized period. */
        void addAll(final InvalidApiKeyException invalid, final MessageLocalizer t, final UserTime time) {
            for (Violation violation : invalid.violationCodes()) {
                String message = ApiKeyCommand.EXPIRY_TOO_LATE.equals(violation.code())
                        && !violation.args().isEmpty() && violation.args().get(0) instanceof Period maximum
                        ? t.text(violation.code(), t.label("field", violation.field()), time.period(maximum))
                        : ViolationMessages.message(violation, t);
                add(violation.field(), message);
            }
        }

        boolean isEmpty() {
            return messages.isEmpty();
        }

        boolean has(final String field) {
            return fields.contains(field);
        }

        List<String> messages() {
            return List.copyOf(messages);
        }
    }
}
