/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.support.ViolationMessages;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The errors of a refused form at their fields (concept accessability.adoc, A11Y-16). The controller adds every error
 * to the summary of the form and names its field; the template then links the entry of the summary to the field
 * ({@link #links()}), marks the field ({@link #invalid(String)}, {@link #css(String)}), and shows the error text at it
 * ({@code dcis/fragments/fieldError.jte}, {@link #errorText(String)}, {@link #describedBy(String, String)}).
 *
 * <p>The object is the model attribute {@value #ATTRIBUTE} next to the view, so a form without errors needs none
 * ({@link #none()}). An error whose field has no input in the form stays plain text in the summary.</p>
 */
public final class FormErrors {
    /** The name of the model attribute and of the template parameter. */
    public static final String ATTRIBUTE = "fieldErrors";
    /** The end of the id of the error text at a field. */
    private static final String ERROR_ID = "-error";

    private final List<String> summary;
    private final UnaryOperator<String> ids;
    private final Map<String, String> links = new LinkedHashMap<>();
    private final Map<String, List<String>> texts = new LinkedHashMap<>();

    /**
     * @param summary the messages of the error summary; new errors are added to this list.
     * @param ids     the id of the input of a field; {@code null} for a field that the form does not show.
     */
    // Explicit constructor: the class writes to the list of the caller on purpose.
    public FormErrors(final List<String> summary, final UnaryOperator<String> ids) {
        this.summary = summary;
        this.ids = ids;
    }

    /**
     * @param summary the messages of the error summary; new errors are added to this list.
     * @param ids     the ids of the inputs by the names of the fields.
     */
    public FormErrors(final List<String> summary, final Map<String, String> ids) {
        this(summary, (UnaryOperator<String>) ids::get);
    }

    /**
     * @return the errors of a form that was not refused.
     */
    public static FormErrors none() {
        return new FormErrors(new ArrayList<>(), Map.of());
    }

    /**
     * Adds an error to the summary and to its field.
     *
     * @param field   the name of the field.
     * @param message the localised message.
     */
    public void add(final String field, final String message) {
        summary.add(message);
        link(message, field == null ? null : ids.apply(field));
    }

    /**
     * Adds the violations of a refused change to the summary and to their fields.
     *
     * @param violations the violations.
     * @param t          the localizer.
     */
    public void addAll(final List<Violation> violations, final MessageLocalizer t) {
        violations.forEach(violation -> add(violation.field(), ViolationMessages.message(violation, t)));
    }

    /**
     * Ties a message to an input if the summary contains the message, for example the message of a shared helper that
     * knows only the summary.
     *
     * @param message the localised message.
     * @param id      the id of the input; {@code null} for none.
     */
    public void link(final String message, final String id) {
        if (id != null && summary.contains(message)) {
            links.putIfAbsent(message, id);
            texts.computeIfAbsent(id, key -> new ArrayList<>()).add(message);
        }
    }

    /**
     * @return the messages of the summary that belong to an input, mapped to the id of the input.
     */
    public Map<String, String> links() {
        return Map.copyOf(links);
    }

    /**
     * @param others the messages of the summary that the view of the form ties to its fields, mapped to the ids.
     * @return {@link #links()} together with the other messages.
     */
    public Map<String, String> links(final Map<String, String> others) {
        Map<String, String> all = new LinkedHashMap<>(others);
        links.forEach(all::putIfAbsent);
        return all;
    }

    /**
     * @param id the id of an input.
     * @return the error text of the input; {@code null} if it is valid.
     */
    public String errorText(final String id) {
        return texts.containsKey(id) ? String.join(" ", texts.get(id)) : null;
    }

    /**
     * @param id the id of an input.
     * @return the value of {@code aria-invalid}: {@code true}, or {@code null} for a valid input.
     */
    public String invalid(final String id) {
        return texts.containsKey(id) ? "true" : null;
    }

    /**
     * @param id the id of an input.
     * @return the CSS class of an invalid input with a leading space; empty for a valid one.
     */
    public String css(final String id) {
        return texts.containsKey(id) ? " is-invalid" : "";
    }

    /**
     * @param id   the id of an input.
     * @param hint the id of the hint of the input; {@code null} for none.
     * @return the value of {@code aria-describedby}: the hint and the error text; {@code null} if there is neither.
     */
    public String describedBy(final String id, final String hint) {
        String described = Stream.of(hint, texts.containsKey(id) ? id + ERROR_ID : null)
                .filter(Objects::nonNull).collect(Collectors.joining(" "));
        return described.isEmpty() ? null : described;
    }
}
