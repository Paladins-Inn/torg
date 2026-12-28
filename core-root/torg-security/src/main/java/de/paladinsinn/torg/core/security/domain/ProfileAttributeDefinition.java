/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain;

import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * A typed extra field of the user profiles, configured by the application (ADR-064) and stored as attribute.
 *
 * @param name       the name: 1 to 64 lowercase letters, digits, or hyphens, starting with a letter.
 * @param type       the type.
 * @param values     the allowed values of an {@link AttributeType#ENUM}; empty for other types.
 * @param reference  the kind of reference of an {@link AttributeType#REFERENCE}; {@code null} for other types.
 * @param required   whether the attribute is required.
 * @param encrypted  whether the persistence stores the value encrypted (ADR-009).
 * @param maxLength  the longest value, 1 to {@value #MAX_LENGTH} characters; an encrypted value counts its UTF-8
 *                   bytes, at most {@value #MAX_ENCRYPTED_LENGTH}.
 * @param visibility who sees the attribute.
 * @param editableBy who edits the attribute; {@link AttributeAccess#PUBLIC} is not allowed.
 */
public record ProfileAttributeDefinition(String name, AttributeType type, List<String> values, String reference,
                                         boolean required, boolean encrypted, int maxLength,
                                         AttributeAccess visibility, AttributeAccess editableBy) {
    /** The longest value of an attribute (column {@code value}). */
    public static final int MAX_LENGTH = 2048;
    /** The longest encrypted value in UTF-8 bytes: the encryption adds an IV, a tag, Base64, and the key id. */
    public static final int MAX_ENCRYPTED_LENGTH = 1400;

    private static final Pattern NAME_PATTERN = Pattern.compile("[a-z][a-z0-9-]{0,63}");

    /**
     * Validates the definition.
     *
     * @throws IllegalArgumentException if the definition is not consistent.
     */
    public ProfileAttributeDefinition {
        if (name == null || !NAME_PATTERN.matcher(name).matches()) {
            throw new IllegalArgumentException("A profile attribute name must have 1 to 64 lowercase letters, digits, "
                    + "or hyphens and start with a letter: " + name);
        }
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(visibility, "visibility");
        Objects.requireNonNull(editableBy, "editableBy");
        values = values == null ? List.of() : List.copyOf(values);
        if (type == AttributeType.ENUM && values.isEmpty()) {
            throw new IllegalArgumentException("An enum attribute needs values: " + name);
        }
        if (type == AttributeType.REFERENCE && (reference == null || reference.isBlank())) {
            throw new IllegalArgumentException("A reference attribute needs the kind of its reference: " + name);
        }
        int limit = encrypted ? MAX_ENCRYPTED_LENGTH : MAX_LENGTH;
        if (maxLength < 1 || maxLength > limit) {
            throw new IllegalArgumentException("The maximum length of a profile attribute must be between 1 and "
                    + limit + ": " + name);
        }
        if (editableBy == AttributeAccess.PUBLIC) {
            throw new IllegalArgumentException("Nobody but the owner or the admin edits a profile attribute: " + name);
        }
    }

    /**
     * @param owner whether the reader owns the profile.
     * @param admin whether the reader is an admin.
     * @return {@code true} if the reader sees the attribute.
     */
    public boolean visibleTo(final boolean owner, final boolean admin) {
        return allows(visibility, owner, admin);
    }

    /**
     * @param owner whether the editor owns the profile.
     * @param admin whether the editor is an admin.
     * @return {@code true} if the editor changes the attribute.
     */
    public boolean editableBy(final boolean owner, final boolean admin) {
        return allows(editableBy, owner, admin);
    }

    private static boolean allows(final AttributeAccess access, final boolean owner, final boolean admin) {
        return switch (access) {
            case PUBLIC -> true;
            case OWNER -> owner || admin;
            case ADMIN -> admin;
        };
    }
}
