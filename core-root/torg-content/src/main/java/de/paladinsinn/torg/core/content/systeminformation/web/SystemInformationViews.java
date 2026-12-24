/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation.web;

import de.paladinsinn.torg.core.application.systeminformation.SystemInformationDraft;
import de.paladinsinn.torg.core.content.article.ArticleRenderer;
import de.paladinsinn.torg.core.content.systeminformation.api.SystemInformationExcerpts;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformation;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformationPolicy;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformationViolation;
import lombok.RequiredArgsConstructor;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/**
 * Builds the view models of the shared fragments of the system information and converts the admin form (ADR-059). The
 * application keeps its own pages, controllers, and menu; it passes the time zone of the user and a formatter for
 * timestamps, so the fragments show local times while the system information stores UTC.
 */
@RequiredArgsConstructor
public class SystemInformationViews {
    private static final String TEXT_FIELD_PREFIX = "texts.";
    private static final String VIOLATION_PREFIX = "system-information.";

    private final ArticleRenderer renderer;
    private final SystemInformationPolicy policy;
    private final SystemInformationFormTimes times;
    private final Clock clock;

    /**
     * @param message   the message.
     * @param format    formats a timestamp in the time zone of the user.
     * @param detailUrl the link to the detail view.
     * @param editUrl   the link to the form.
     * @return the row of the history list.
     */
    public SystemInformationRow row(final SystemInformation message, final Function<OffsetDateTime, String> format,
                                    final String detailUrl, final String editUrl) {
        return new SystemInformationRow(message.getId(), SystemInformationExcerpts.of(message,
                policy.getDefaultLanguage()), formatted(message.getStart(), format), formatted(message.getEnd(), format),
                formatted(message.getArchived(), format), message.isCurrent(), detailUrl, editUrl, message.getAuthor());
    }

    /**
     * @param message       the message.
     * @param format        formats a timestamp in the time zone of the user.
     * @param editUrl       the link to the form.
     * @param deleteAction  the target of the delete form; {@code null} hides the button. Only the current message can
     *                      be deleted.
     * @param backUrl       the target of the back link.
     * @param csrfParameter the name of the CSRF parameter; {@code null} without CSRF protection.
     * @param csrfToken     the CSRF token; {@code null} without CSRF protection.
     * @return the detail view with the texts rendered and sanitised.
     */
    public SystemInformationDetailView detail(final SystemInformation message,
                                              final Function<OffsetDateTime, String> format, final String editUrl,
                                              final String deleteAction, final String backUrl,
                                              final String csrfParameter, final String csrfToken) {
        var blocks = message.getTexts().entrySet().stream()
                .map(text -> new SystemInformationTextBlock(text.getKey(), label(text.getKey()),
                        renderer.render(text.getValue())))
                .toList();
        return new SystemInformationDetailView(message.getId(), message.isCurrent(),
                message.isShownAt(OffsetDateTime.now(clock)), blocks, formatted(message.getStart(), format),
                formatted(message.getEnd(), format), formatted(message.getCreated(), format),
                formatted(message.getModified(), format), formatted(message.getArchived(), format), editUrl,
                message.isCurrent() ? deleteAction : null, backUrl, csrfParameter, csrfToken, message.getAuthor());
    }

    /**
     * @param message the message to change; {@code null} for an empty form of a new message.
     * @param zone    the time zone of the user.
     * @return the form filled with the message.
     */
    public SystemInformationForm form(final SystemInformation message, final ZoneId zone) {
        var form = new SystemInformationForm();
        if (message != null) {
            form.setTexts(new LinkedHashMap<>(message.getTexts()));
            form.setStartDate(message.getStart() == null ? null : times.dateOf(message.getStart(), zone));
            form.setEndDate(message.getEnd() == null ? null : times.dateOf(message.getEnd(), zone));
            form.setVersion(message.getVersion());
        }
        return form;
    }

    /**
     * Converts the form into a draft. A date that equals the date of the changed message keeps the exact timestamp of
     * the message, so a change of the text alone never moves the time window, even if the window was set to a time of
     * day through the REST API.
     *
     * @param form     the bound form.
     * @param zone     the time zone of the user.
     * @param original the changed message; {@code null} for a new message.
     * @return the draft for the use cases.
     */
    public SystemInformationDraft draft(final SystemInformationForm form, final ZoneId zone,
                                        final SystemInformation original) {
        var start = keep(form.getStartDate(), original == null ? null : original.getStart(), zone, true);
        var end = keep(form.getEndDate(), original == null ? null : original.getEnd(), zone, false);
        return new SystemInformationDraft(form.getTexts(), start, end);
    }

    /**
     * @param form          the bound form.
     * @param action        the target of the form.
     * @param cancelUrl     the target of the cancel link.
     * @param violations    the violations of the last submission; empty for none.
     * @param text          the UI texts, for example {@link SystemInformationTexts#forLocale(Locale)}.
     * @param csrfParameter the name of the CSRF parameter; {@code null} without CSRF protection.
     * @param csrfToken     the CSRF token; {@code null} without CSRF protection.
     * @return the view of the form with one text field per configured language and the errors at their fields.
     */
    public SystemInformationFormView formView(final SystemInformationForm form, final String action,
                                              final String cancelUrl,
                                              final List<SystemInformationViolation> violations,
                                              final Function<String, String> text, final String csrfParameter,
                                              final String csrfToken) {
        var errors = new HashMap<String, String>();
        var global = new ArrayList<String>();
        for (SystemInformationViolation violation : violations) {
            var message = text.apply(VIOLATION_PREFIX + violation.code());
            var field = fieldOf(violation.field());
            if (field == null) {
                global.add(message);
            } else {
                errors.putIfAbsent(field, message);
            }
        }
        var entered = policy.normalise(form.getTexts());
        var fields = policy.getLanguages().stream()
                .map(language -> new SystemInformationTextField(language, label(language),
                        entered.getOrDefault(language, ""), errors.get(TEXT_FIELD_PREFIX + language),
                        language.equals(policy.getDefaultLanguage())))
                .toList();
        // Errors of texts in languages that the form does not show belong to no field.
        errors.entrySet().stream()
                .filter(error -> error.getKey().startsWith(TEXT_FIELD_PREFIX)
                        && !policy.getLanguages().contains(error.getKey().substring(TEXT_FIELD_PREFIX.length())))
                .forEach(error -> global.add(error.getValue()));
        return new SystemInformationFormView(action, fields, date(form.getStartDate()), date(form.getEndDate()),
                form.getVersion(), errors.get("start"), errors.get("end"), global, policy.getMaxLength(), cancelUrl,
                csrfParameter, csrfToken);
    }

    /**
     * @param language a language code.
     * @return the name of the language in that language with a capital first letter, for example {@code Deutsch}.
     */
    public static String label(final String language) {
        var locale = Locale.forLanguageTag(language);
        var name = locale.getDisplayLanguage(locale);
        if (name.isEmpty() || name.equalsIgnoreCase(language)) {
            return language;
        }
        return name.substring(0, 1).toUpperCase(locale) + name.substring(1);
    }

    private OffsetDateTime keep(final LocalDate date, final OffsetDateTime original, final ZoneId zone,
                                final boolean start) {
        if (date == null) {
            return null;
        }
        if (original != null && date.equals(times.dateOf(original, zone))) {
            return original;
        }
        return start ? times.startOf(date, zone) : times.endOf(date, zone);
    }

    private static String fieldOf(final String field) {
        if (field == null) {
            return null;
        }
        if (field.startsWith(TEXT_FIELD_PREFIX) || "start".equals(field) || "end".equals(field)) {
            return field;
        }
        return null;
    }

    private static String formatted(final OffsetDateTime value, final Function<OffsetDateTime, String> format) {
        return value == null ? null : format.apply(value);
    }

    private static String date(final LocalDate value) {
        return value == null ? "" : value.toString();
    }
}
