/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import de.paladinsinn.torg.core.i18n.time.FormResult;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyChange;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyCommand;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyDetails;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyQuery;
import de.paladinsinn.torg.core.security.application.port.in.InvalidApiKeyException;
import de.paladinsinn.torg.core.security.application.port.in.IssuedApiKey;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccessDeniedException;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.ApiKey;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import de.paladinsinn.torg.core.security.web.UserProfileViews.ApiKeyInput;
import de.paladinsinn.torg.core.security.web.UserProfileViews.FormErrors;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.View;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The API keys of a profile on the shared profile pages (ADR-061, ADR-064): the API keys tab (a fragment that HTMX
 * loads), the form of a new key, the page that shows a new key once, the form that changes a key, and the revocation.
 * Only the owner creates keys and changes their description, roles, and expiry; only an admin changes the rate limit;
 * the owner and the admin list and revoke them. The use cases check every permission again. The expiry is a date field:
 * the key works until the end of the chosen day in the time zone of the user. There is no REST API for the keys.
 */
@Controller
@RequestMapping("${torg.security.web.base-path:" + UserProfileWebSettings.DEFAULT_BASE_PATH + "}"
        + UserProfilePagesController.BY_ID + "/" + UserProfileViews.TAB_API_KEYS)
@RequiredArgsConstructor
public class UserProfileApiKeyPagesController {
    private static final String KEY = "/{keyId:[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}}";
    private static final String FRAGMENT = "torg/user-profile/apiKeys";
    private static final String FIELD_ROLES = "roles";
    private static final String FIELD_EXPIRES = "expires";
    private static final String FIELD_RATE_LIMIT = "rateLimit";

    private final ApiKeyQuery query;
    private final ApiKeyCommand command;
    private final UserProfileQuery profiles;
    private final ProfileAccess access;
    private final SecurityCallerFactory callers;
    private final UserProfileViews views;
    private final UserProfileWebSettings settings;
    private final UserTime time;

    /**
     * @param id             the id of the profile.
     * @param authentication the owner or an admin.
     * @param request        the request.
     * @param model          the model.
     * @return the fragment of the API keys tab.
     */
    @GetMapping
    public String list(@PathVariable final UUID id, final Authentication authentication,
                       final HttpServletRequest request, final Model model) {
        SecurityCaller caller = callers.from(authentication);
        profiles.get(id, caller);
        UserProfileTexts t = texts();
        model.addAttribute("view", views.apiKeys(request, id, query.list(id, caller), caller, t));
        model.addAttribute("t", t);
        return FRAGMENT;
    }

    /**
     * @param id             the id of the own profile.
     * @param authentication the owner.
     * @param request        the request.
     * @param model          the model.
     * @return the form of a new key.
     */
    @GetMapping("/new")
    public String form(@PathVariable final UUID id, final Authentication authentication,
                       final HttpServletRequest request, final Model model) {
        SecurityCaller caller = callers.from(authentication);
        UserProfile profile = profiles.get(id, caller);
        if (!caller.owns(id)) {
            // Only the owner creates keys; the use case checks it again when the form is sent.
            throw new ProfileAccessDeniedException(caller.logId(), id);
        }
        // The privileged roles are never preselected: the owner chooses them on purpose (least privilege).
        Set<String> preselected = profile.getRoles().stream()
                .filter(role -> !query.lifetime().isPrivileged(Set.of(role))).collect(Collectors.toSet());
        ApiKeyInput input = new ApiKeyInput("", preselected, views.latestDay(preselected).toString(), "");
        return form(model, request, profile, null, input, true, false, new FormErrors());
    }

    /**
     * @param id             the id of the own profile.
     * @param description    what the owner uses the key for.
     * @param roles          the chosen roles; none for a key without a role.
     * @param expires        the last day of the validity ({@code yyyy-MM-dd}) in the zone of the user.
     * @param authentication the owner.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return the page that shows the new key once, or the form with the errors.
     */
    @PostMapping
    @SuppressWarnings("java:S107") // a form handler takes its request parameters and the servlet objects
    public String create(
            @PathVariable final UUID id,
            @RequestParam(defaultValue = "") final String description,
            @RequestParam(name = FIELD_ROLES, required = false) final List<String> roles,
            @RequestParam(defaultValue = "") final String expires,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        SecurityCaller caller = callers.from(authentication);
        UserProfile profile = profiles.get(id, caller);
        UserProfileTexts t = texts();
        ApiKeyInput input = new ApiKeyInput(description, roles == null ? Set.of() : Set.copyOf(roles), expires, "");
        FormErrors errors = new FormErrors();
        Instant expiry = expiry(input, errors, t);
        if (!errors.isEmpty()) {
            return rejected(response, model, request, profile, null, input, true, false, errors);
        }
        try {
            IssuedApiKey issued = command.create(id, new ApiKeyDetails(description, input.roles(), expiry), caller);
            // The page carries the secret: no cache may keep it (ADR-061).
            response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
            model.addAttribute(UserProfilePage.MODEL, new UserProfilePage(t.text("user-profile.api-key.created.title"),
                    UserProfilePage.Kind.API_KEY_CREATED,
                    views.apiKeyCreated(request, id, issued.key(), issued.secret(), t), t));
            return settings.layoutView();
        } catch (InvalidApiKeyException invalid) {
            addAll(errors, invalid, t);
            return rejected(response, model, request, profile, null, input, true, false, errors);
        }
    }

    /**
     * @param id             the id of the profile.
     * @param keyId          the id of the key.
     * @param authentication the owner or an admin.
     * @param request        the request.
     * @param model          the model.
     * @return the form that changes the key.
     */
    @GetMapping(KEY + "/edit")
    public String edit(@PathVariable final UUID id, @PathVariable final UUID keyId,
                       final Authentication authentication, final HttpServletRequest request, final Model model) {
        SecurityCaller caller = callers.from(authentication);
        UserProfile profile = profiles.get(id, caller);
        boolean edits = caller.owns(id);
        boolean limits = access.isAdmin(caller);
        ApiKey key = query.get(id, keyId, caller);
        // A role that the owner lost is no longer offered: saving the form drops it from the key.
        ApiKeyInput input = new ApiKeyInput(key.getDescription(), key.effectiveRoles(profile.getRoles()),
                key.getExpires().atZone(time.zone()).toLocalDate().toString(),
                Integer.toString(key.getRateLimit()));
        return form(model, request, profile, key, input, edits, limits, new FormErrors());
    }

    /**
     * @param id             the id of the profile.
     * @param keyId          the id of the key.
     * @param description    what the owner uses the key for; owner only.
     * @param roles          the chosen roles; owner only.
     * @param expires        the last day of the validity ({@code yyyy-MM-dd}) in the zone of the user; owner only.
     * @param rateLimit      the most requests per minute, {@code -1} for no limit; admin only.
     * @param authentication the owner or an admin.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the API keys tab, or the form with the errors.
     */
    @PostMapping(KEY)
    @SuppressWarnings("java:S107") // a form handler takes its request parameters and the servlet objects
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
        SecurityCaller caller = callers.from(authentication);
        UserProfile profile = profiles.get(id, caller);
        boolean edits = caller.owns(id);
        boolean limits = access.isAdmin(caller);
        ApiKey key = query.get(id, keyId, caller);
        UserProfileTexts t = texts();
        ApiKeyInput input = new ApiKeyInput(description, roles == null ? Set.of() : Set.copyOf(roles), expires,
                rateLimit);
        FormErrors errors = new FormErrors();
        ApiKeyDetails details = edits ? new ApiKeyDetails(description, input.roles(), expiry(input, errors, t)) : null;
        Integer limit = limits ? rateLimit(rateLimit, errors, t) : null;
        if (!errors.isEmpty()) {
            return rejected(response, model, request, profile, key, input, edits, limits, errors);
        }
        try {
            command.update(id, keyId, new ApiKeyChange(details, limit), caller);
        } catch (InvalidApiKeyException invalid) {
            addAll(errors, invalid, t);
            return rejected(response, model, request, profile, key, input, edits, limits, errors);
        }
        return redirect(request, id);
    }

    /**
     * @param id             the id of the profile.
     * @param keyId          the id of the key.
     * @param authentication the owner or an admin.
     * @param request        the request.
     * @return a redirect to the API keys tab.
     */
    @PostMapping(KEY + "/delete")
    public String revoke(@PathVariable final UUID id, @PathVariable final UUID keyId,
                         final Authentication authentication, final HttpServletRequest request) {
        command.revoke(id, keyId, callers.from(authentication));
        return redirect(request, id);
    }

    /** The expiry: the end of the chosen day in the zone of the user; {@code null} if blank (the use case rejects it). */
    private Instant expiry(final ApiKeyInput input, final FormErrors errors, final UserProfileTexts t) {
        if (input.expires().isBlank()) {
            return null;
        }
        FormResult<OffsetDateTime> day = time.endOfDay(input.expires());
        if (!day.isValid()) {
            errors.add(FIELD_EXPIRES, t.text("user-profile.api-key.expires.invalid"));
        }
        return day.value().map(OffsetDateTime::toInstant).orElse(null);
    }

    private static Integer rateLimit(final String value, final FormErrors errors, final UserProfileTexts t) {
        try {
            return Integer.valueOf(value.strip());
        } catch (NumberFormatException invalid) {
            errors.add(FIELD_RATE_LIMIT, t.text("violation.api-key-rate-limit", t.field(FIELD_RATE_LIMIT),
                    ApiKey.MAX_RATE_LIMIT));
            return null;
        }
    }

    private void addAll(final FormErrors errors, final InvalidApiKeyException invalid, final UserProfileTexts t) {
        List<String> messages = views.messages(invalid.getViolations(), t);
        for (int i = 0; i < messages.size(); i++) {
            errors.add(invalid.getViolations().get(i).field(), messages.get(i));
        }
    }

    @SuppressWarnings("java:S107") // the form needs the key, the profile, the input, the permissions, and the errors
    private String rejected(final HttpServletResponse response, final Model model, final HttpServletRequest request,
                            final UserProfile profile, final ApiKey key, final ApiKeyInput input, final boolean edits,
                            final boolean limits, final FormErrors errors) {
        response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
        return form(model, request, profile, key, input, edits, limits, errors);
    }

    @SuppressWarnings("java:S107") // the form needs the key, the profile, the input, the permissions, and the errors
    private String form(final Model model, final HttpServletRequest request, final UserProfile profile,
                        final ApiKey key, final ApiKeyInput input, final boolean edits, final boolean limits,
                        final FormErrors errors) {
        UserProfileTexts t = texts();
        String title = key == null ? t.text("user-profile.api-key.form.title")
                : t.text("user-profile.api-key.form.edit-title", key.getPrefix());
        model.addAttribute(UserProfilePage.MODEL, new UserProfilePage(title, UserProfilePage.Kind.API_KEY_FORM,
                views.apiKeyForm(request, profile, key, input, edits, limits, errors, t), t, errors.atFields()));
        return settings.layoutView();
    }

    private static UserProfileTexts texts() {
        return UserProfileTexts.forLocale(LocaleContextHolder.getLocale());
    }

    private String redirect(final HttpServletRequest request, final UUID id) {
        request.setAttribute(View.RESPONSE_STATUS_ATTRIBUTE, HttpStatus.SEE_OTHER);
        return "redirect:" + settings.basePath() + "/" + id + "?tab=" + UserProfileViews.TAB_API_KEYS;
    }
}
