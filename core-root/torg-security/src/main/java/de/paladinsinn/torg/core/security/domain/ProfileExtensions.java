/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * The configured profile extensions of an application (ADR-064): the typed extra fields of the user profiles. They
 * check the values of their type; a {@code ProfileExtension} of the application checks references.
 */
public final class ProfileExtensions {
    /** No extensions. */
    public static final ProfileExtensions NONE = new ProfileExtensions(List.of());

    private final Map<String, ProfileAttributeDefinition> definitions;

    /**
     * @param definitions the definitions; names are unique.
     * @throws IllegalArgumentException if a name occurs twice.
     */
    public ProfileExtensions(final List<ProfileAttributeDefinition> definitions) {
        Map<String, ProfileAttributeDefinition> byName = new LinkedHashMap<>();
        for (ProfileAttributeDefinition definition : definitions) {
            if (byName.put(definition.name(), definition) != null) {
                throw new IllegalArgumentException("A profile attribute is defined twice: " + definition.name());
            }
        }
        this.definitions = byName;
    }

    /**
     * @return the definitions in the configured order.
     */
    public List<ProfileAttributeDefinition> definitions() {
        return List.copyOf(definitions.values());
    }

    /**
     * @param name the name of an attribute.
     * @return its definition, if it is configured.
     */
    public Optional<ProfileAttributeDefinition> definition(final String name) {
        return Optional.ofNullable(definitions.get(name));
    }

    /**
     * @param attributes the attributes of a profile; blank values count as missing.
     * @return the violations of the types, lengths, allowed values, and required attributes; references are checked by
     *         the profile extensions of the application.
     */
    public List<Violation> violationsOf(final Map<String, String> attributes) {
        List<Violation> result = new ArrayList<>();
        new TreeMap<>(attributes).forEach((name, value) -> {
            ProfileAttributeDefinition definition = definitions.get(name);
            if (definition == null) {
                result.add(Violation.of(name, Violation.UNKNOWN_ATTRIBUTE, name));
            } else if (lengthOf(value, definition) > definition.maxLength()) {
                result.add(Violation.of(name, Violation.LENGTH, 0, definition.maxLength()));
            } else if (definition.type() == AttributeType.ENUM && !definition.values().contains(value)) {
                result.add(Violation.of(name, Violation.NOT_ALLOWED, definition.values()));
            }
        });
        definitions.values().stream()
                .filter(ProfileAttributeDefinition::required)
                .filter(definition -> !attributes.containsKey(definition.name()))
                .forEach(definition -> result.add(Violation.of(definition.name(), Violation.REQUIRED)));
        return List.copyOf(result);
    }

    /** An encrypted value counts its UTF-8 bytes, so the encrypted text fits its column. */
    private static int lengthOf(final String value, final ProfileAttributeDefinition definition) {
        return definition.encrypted() ? value.getBytes(StandardCharsets.UTF_8).length : value.length();
    }

    /**
     * Applies the edits that the editor may make: an attribute that the editor may not edit keeps its stored value; a
     * {@code null} or blank value removes an attribute; values are stripped.
     *
     * @param stored    the stored attributes.
     * @param requested the requested attributes.
     * @param owner     whether the editor owns the profile.
     * @param admin     whether the editor is an admin.
     * @return the attributes after the change.
     */
    public Map<String, String> merge(final Map<String, String> stored, final Map<String, String> requested,
                                     final boolean owner, final boolean admin) {
        Map<String, String> result = new TreeMap<>(stored);
        requested.forEach((name, value) -> {
            ProfileAttributeDefinition definition = definitions.get(name);
            if (definition != null && !definition.editableBy(owner, admin)) {
                return;
            }
            if (value == null || value.isBlank()) {
                result.remove(name);
            } else {
                result.put(name, value.strip());
            }
        });
        return result;
    }

    /**
     * @param attributes the attributes of a profile.
     * @param owner      whether the reader owns the profile.
     * @param admin      whether the reader is an admin.
     * @return the attributes that the reader sees; unconfigured attributes are hidden.
     */
    public Map<String, String> visible(final Map<String, String> attributes, final boolean owner,
                                       final boolean admin) {
        Map<String, String> result = new TreeMap<>();
        attributes.forEach((name, value) -> {
            ProfileAttributeDefinition definition = definitions.get(name);
            if (definition != null && definition.visibleTo(owner, admin)) {
                result.put(name, value);
            }
        });
        return result;
    }
}
