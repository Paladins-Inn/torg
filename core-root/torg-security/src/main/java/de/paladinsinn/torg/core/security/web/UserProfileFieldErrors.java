/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The errors of a refused form of the shared profile pages at their fields (concept accessability.adoc, A11Y-16): the
 * error summary links each message to the input of its field, and the input names the error text with
 * {@code aria-describedby}. The pages carry it next to the view model, so a page without errors needs none.
 */
public final class UserProfileFieldErrors {
    /** The name of the model attribute of a fragment that HTMX loads. */
    public static final String ATTRIBUTE = "fieldErrors";
    /** The start of the ids of the inputs of the attributes of the profile extensions. */
    private static final String ATTRIBUTE_ID = "torg-up-attribute-";
    /** The inputs of the fields of the profile; the attributes of the profile extensions derive theirs. */
    private static final Map<String, String> IDS = Map.of("name", "torg-up-name", "timeZone", "torg-up-time-zone",
            "preferredNotificationChannel", "torg-up-channel", "driveThruRpgApiKey", "torg-up-drivethru-key",
            "visibility", "torg-up-history-visibility", "data", "torg-up-history-data");
    /** The inputs of the fields of an API key. */
    private static final Map<String, String> API_KEY_IDS = Map.of("description", "torg-up-ak-description",
            "roles", "torg-up-ak-roles", "expires", "torg-up-ak-expires", "rateLimit", "torg-up-ak-rate-limit");
    /** The fields without an input of their own: their messages stay plain text in the summary. */
    private static final List<String> WITHOUT_INPUT = List.of("role", "roles", "email");

    private final Map<String, String> links = new LinkedHashMap<>();
    private final Map<String, List<String>> texts = new LinkedHashMap<>();

    private UserProfileFieldErrors() {
    }

    /**
     * @return the errors of a form that was not refused.
     */
    public static UserProfileFieldErrors none() {
        return new UserProfileFieldErrors();
    }

    /**
     * @param fields   the fields of the violations.
     * @param messages the localized messages in the same order.
     * @return the errors of a form of the profile.
     */
    static UserProfileFieldErrors ofProfile(final List<String> fields, final List<String> messages) {
        UserProfileFieldErrors errors = none();
        for (int i = 0; i < messages.size(); i++) {
            String field = fields.get(i);
            errors.add(WITHOUT_INPUT.contains(field) ? null : IDS.getOrDefault(field, ATTRIBUTE_ID + field),
                    messages.get(i));
        }
        return errors;
    }

    /**
     * @param fields   the fields of the violations.
     * @param messages the localized messages in the same order.
     * @return the errors of the form of an API key.
     */
    static UserProfileFieldErrors ofApiKey(final List<String> fields, final List<String> messages) {
        UserProfileFieldErrors errors = none();
        for (int i = 0; i < messages.size(); i++) {
            errors.add(API_KEY_IDS.get(fields.get(i)), messages.get(i));
        }
        return errors;
    }

    private void add(final String id, final String message) {
        if (id != null) {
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
     * @param id the id of an input.
     * @return the error text of the input; {@code null} if it is valid.
     */
    public String text(final String id) {
        return texts.containsKey(id) ? String.join(" ", texts.get(id)) : null;
    }

    /**
     * @param id   the id of an input.
     * @param hint the ids of its hints; {@code null} for none.
     * @return the value of {@code aria-describedby}: the hints and the error text; {@code null} if there is neither.
     */
    public String describedBy(final String id, final String hint) {
        String described = Stream.of(hint, texts.containsKey(id) ? id + "-error" : null).filter(Objects::nonNull)
                .collect(Collectors.joining(" "));
        return described.isEmpty() ? null : described;
    }
}
